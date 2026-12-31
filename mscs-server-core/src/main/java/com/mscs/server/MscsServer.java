package com.mscs.server;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模组服共享核心：曲库、协议、传输、权限与会话状态。
 * Fabric / Forge 服务端模组各自只负责网络、指令和 tick 事件接入。
 */
public final class MscsServer {
    private static final String README_TEXT =
            "把你想让服务器播放的 MP3 放进这个目录，游戏会自动识别，无需注册或重启。\n" +
            "文件名即曲目名，用 /ms play <文件名> 指定播放（可按 Tab 补全）。\n" +
            "客户端本地没有该 MP3 时，服务端会分块下发到 config/ms/tmp/current_cache.tmp，播完自动清理。\n" +
            "子命令: /ms play|pause|resume|stop|seek|list|st|reload\n" +
            "权限: OP / 控制台默认 4 级，普通玩家 0 级，等级开关用 /ms st 调整\n";

    private final ServerAdapter adapter;
    private final File configDir;
    private final Permissions permissions;
    private final SongLibrary library;
    private final TransferManager transfers;
    private final Set<UUID> capablePlayers = ConcurrentHashMap.newKeySet();
    private int tickCounter;

    public MscsServer(ServerAdapter adapter, File configDir) {
        this.adapter = adapter;
        this.configDir = configDir;
        this.permissions = new Permissions(new File(configDir, "permissions.yml"));
        this.library = new SongLibrary(new File(configDir, "songs"));
        this.transfers = new TransferManager(this);
    }

    public void init() {
        File songsDir = library.getDirectory();
        if (!songsDir.exists() && !songsDir.mkdirs()) {
            adapter.warn("无法创建 songs/ 目录: " + songsDir);
        }
        writeReadme(new File(songsDir, "说明.txt"));
        library.refreshIfChanged();
        adapter.log("已启用，通道 " + Protocol.CHANNEL + "，曲目 " + library.names().size() + " 首");
    }

    public void tick() {
        if (++tickCounter % 20 == 0) {
            library.refreshIfChanged();
        }
        // 玩家退出时清理会话与传输，避免跨服残留
        capablePlayers.removeIf(uuid -> {
            if (!adapter.isOnline(uuid)) {
                transfers.cancel(uuid);
                return true;
            }
            return false;
        });
        transfers.tick();
    }

    public void handle(UUID uuid, String playerName, byte[] payload) {
        try (DataInputStream dis = Protocol.reader(payload)) {
            int type = dis.readInt();
            switch (type) {
                case Protocol.HELLO -> {
                    int version = dis.readInt();
                    if (version != Protocol.VERSION) {
                        adapter.warn("玩家 " + playerName + " 客户端协议版本 " + version
                                + " 与服务端 " + Protocol.VERSION + " 不一致");
                    }
                    capablePlayers.add(uuid);
                }
                case Protocol.NEED_FILE -> {
                    String fileName = dis.readUTF();
                    File file = library.get(fileName);
                    if (file != null) {
                        transfers.start(uuid, fileName, file);
                    } else {
                        adapter.warn("玩家 " + playerName + " 请求的文件不存在: " + fileName);
                    }
                }
                case Protocol.ACK -> {
                    String fileName = dis.readUTF();
                    int result = dis.readInt();
                    if (result != Protocol.ACK_OK) {
                        adapter.log("玩家 " + playerName + " 播放 " + fileName + " 回报结果码 " + result);
                    }
                }
                default -> { /* 忽略未知包 */ }
            }
        } catch (IOException e) {
            adapter.warn("解析 " + playerName + " 的通道消息失败: " + e.getMessage());
        }
    }

    public void onDisconnect(UUID uuid) {
        capablePlayers.remove(uuid);
        transfers.cancel(uuid);
    }

    public void shutdown() {
        transfers.cancelAll();
        permissions.save();
    }

    public ServerAdapter adapter() { return adapter; }
    public void log(String message) { adapter.log("[MSCS] " + message); }
    public void warn(String message) { adapter.warn("[MSCS] " + message); }
    public File configDir() { return configDir; }
    public Permissions permissions() { return permissions; }
    public SongLibrary library() { return library; }
    public TransferManager transfers() { return transfers; }

    public boolean isCapable(UUID uuid) {
        return capablePlayers.contains(uuid);
    }

    public void send(UUID uuid, byte[] payload) {
        adapter.send(uuid, payload);
    }

    /** 返回无法接收音乐（未装客户端模组）的玩家名 */
    public List<String> play(String fileName, Collection<UUID> targets) throws IOException {
        byte[] packet = Protocol.play(fileName);
        List<String> incapable = new java.util.ArrayList<>();
        for (UUID uuid : targets) {
            if (!isCapable(uuid)) {
                incapable.add(nameOf(uuid));
                continue;
            }
            transfers.cancel(uuid);
            send(uuid, packet);
        }
        return incapable;
    }

    public void control(int type, Collection<UUID> targets) throws IOException {
        byte[] packet = Protocol.control(type);
        for (UUID uuid : targets) {
            if (!isCapable(uuid)) continue;
            if (type == Protocol.STOP) transfers.cancel(uuid);
            send(uuid, packet);
        }
    }

    public void seek(boolean absolute, long millis, Collection<UUID> targets) throws IOException {
        byte[] packet = Protocol.seek(absolute, millis);
        for (UUID uuid : targets) {
            if (!isCapable(uuid)) continue;
            send(uuid, packet);
        }
    }

    public String nameOf(UUID uuid) {
        for (ServerAdapter.PlayerInfo p : adapter.onlinePlayers()) {
            if (p.uuid().equals(uuid)) return p.name();
        }
        return uuid.toString();
    }

    public static List<Button> barButtons() {
        return List.of(
                new Button("[暂停]", "yellow", "/ms pause"),
                new Button(" [+10s]", "green", "/ms seek +10"),
                new Button(" [-10s]", "green", "/ms seek -10"),
                new Button(" [停止]", "red", "/ms stop")
        );
    }

    public record Button(String label, String color, String command) {}

    private void writeReadme(File file) {
        if (file.exists()) return;
        try {
            Files.write(file.toPath(), README_TEXT.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            adapter.warn("无法写入说明.txt: " + e.getMessage());
        }
    }
}
