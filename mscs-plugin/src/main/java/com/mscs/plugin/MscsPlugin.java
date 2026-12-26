package com.mscs.plugin;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 音乐共享系统 —— 服务端插件（Bukkit/Spigot 标准 API，一个 jar 通用）。
 * 支持 Paper / Purpur / Spigot / CraftBukkit 等 26.4 / 26.4.1 主流插件服，不依赖 Paper 专有 API。
 */
public final class MscsPlugin extends JavaPlugin implements PluginMessageListener, Listener {
    private static final String README_TEXT =
            "把你想让服务器播放的 MP3 放进这个目录，游戏会自动识别，无需注册或重启。\n" +
            "文件名即曲目名，用 /ms play <文件名> 指定播放（可按 Tab 补全）。\n" +
            "客户端本地没有该 MP3 时，服务端会分块下发到 config/ms/tmp/current_cache.tmp，播完自动清理。\n" +
            "子命令: /ms play|pause|resume|stop|seek|list|st|reload\n" +
            "权限节点: mscs.level.1 ~ mscs.level.4（在权限插件里给管理员组配置）\n";

    private final Set<UUID> capablePlayers = ConcurrentHashMap.newKeySet();
    private Permissions permissions;
    private SongLibrary library;
    private TransferManager transfers;
    private int scanTask;

    @Override
    public void onEnable() {
        File songsDir = new File(getDataFolder(), "songs");
        if (!songsDir.exists() && !songsDir.mkdirs()) {
            getLogger().severe("无法创建 songs/ 目录: " + songsDir);
        }
        writeReadme(new File(songsDir, "说明.txt"));

        permissions = new Permissions(new File(getDataFolder(), "permissions.yml"));
        library = new SongLibrary(songsDir);
        library.refreshIfChanged();
        transfers = new TransferManager(this);

        Bukkit.getMessenger().registerIncomingPluginChannel(this, Protocol.CHANNEL, this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(this, Protocol.CHANNEL);

        MusicCommand cmd = new MusicCommand(this);
        if (getCommand("ms") != null) {
            getCommand("ms").setExecutor(cmd);
            getCommand("ms").setTabCompleter(cmd);
        } else {
            getLogger().severe("plugin.yml 缺少 /ms 指令注册");
        }

        Bukkit.getPluginManager().registerEvents(this, this);
        scanTask = Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> library.refreshIfChanged(), 100L, 100L).getTaskId();
        getLogger().info("已启用，通道 " + Protocol.CHANNEL + "，曲目 " + library.names().size() + " 首");
    }

    @Override
    public void onDisable() {
        if (scanTask != 0) Bukkit.getScheduler().cancelTask(scanTask);
        transfers.cancelAll();
        Bukkit.getMessenger().unregisterIncomingPluginChannel(this, Protocol.CHANNEL);
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(this, Protocol.CHANNEL);
        if (permissions != null) permissions.save();
    }

    public Permissions permissions() { return permissions; }
    public SongLibrary library() { return library; }
    public TransferManager transfers() { return transfers; }

    public boolean isCapable(org.bukkit.entity.Player player) {
        return capablePlayers.contains(player.getUniqueId());
    }

    public void send(org.bukkit.entity.Player player, byte[] payload) {
        player.sendPluginMessage(this, Protocol.CHANNEL, payload);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        capablePlayers.remove(uuid);
        transfers.cancel(uuid);
    }

    @Override
    public void onPluginMessageReceived(String channel, org.bukkit.entity.Player player, byte[] message) {
        if (!Protocol.CHANNEL.equals(channel)) return;
        try (DataInputStream dis = Protocol.reader(message)) {
            int type = dis.readInt();
            switch (type) {
                case Protocol.HELLO: {
                    int version = dis.readInt();
                    if (version != Protocol.VERSION) {
                        getLogger().warning("玩家 " + player.getName() + " 客户端协议版本 " + version + " 与服务端 " + Protocol.VERSION + " 不一致");
                    }
                    capablePlayers.add(player.getUniqueId());
                    break;
                }
                case Protocol.NEED_FILE: {
                    String fileName = dis.readUTF();
                    File file = library.get(fileName);
                    if (file != null) {
                        transfers.start(player, fileName, file);
                    } else {
                        getLogger().warning("玩家 " + player.getName() + " 请求的文件不存在: " + fileName);
                    }
                    break;
                }
                case Protocol.ACK: {
                    String fileName = dis.readUTF();
                    int result = dis.readInt();
                    if (result != Protocol.ACK_OK) {
                        getLogger().fine("玩家 " + player.getName() + " 播放 " + fileName + " 回报结果码 " + result);
                    }
                    break;
                }
                default:
                    break;
            }
        } catch (IOException e) {
            getLogger().warning("解析 " + player.getName() + " 的通道消息失败: " + e.getMessage());
        }
    }

    private void writeReadme(File file) {
        if (file.exists()) return;
        try {
            Files.write(file.toPath(), README_TEXT.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            getLogger().warning("无法写入说明.txt: " + e.getMessage());
        }
    }
}
