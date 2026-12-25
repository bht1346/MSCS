package com.mscs.plugin;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** /ms 指令与 Tab 补全：补全项全部来自实时扫描结果 */
public final class MusicCommand implements CommandExecutor, TabCompleter {
    private static final String PREFIX = ChatColor.GOLD + "[MSCS] " + ChatColor.RESET;
    private static final List<String> SUBCOMMANDS = List.of(
            "play", "pause", "resume", "stop", "seek", "list", "st", "reload"
    );

    private final MscsPlugin plugin;

    public MusicCommand(MscsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(PREFIX + "用法: /ms <play|pause|resume|stop|seek|list|st|reload>");
            return true;
        }

        String sub = args[0].toLowerCase(java.util.Locale.ROOT);
        Permissions perms = plugin.permissions();

        switch (sub) {
            case "play": {
                if (!checkPlayAllowed(sender, perms)) return true;
                if (args.length < 2) {
                    sender.sendMessage(PREFIX + "用法: /ms play <文件名> [玩家|@a]");
                    return true;
                }
                String fileName = args[1];
                if (plugin.library().get(fileName) == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "服务端 songs/ 目录没有这首音乐: " + fileName);
                    return true;
                }
                List<Player> targets = resolveTargets(sender, args.length >= 3 ? args[2] : null);
                if (targets == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "找不到该玩家或该玩家不在线");
                    return true;
                }
                List<String> incapable = new ArrayList<>();
                for (Player target : targets) {
                    if (!plugin.isCapable(target)) {
                        incapable.add(target.getName());
                        continue;
                    }
                    plugin.transfers().cancel(target.getUniqueId());
                    try {
                        plugin.send(target, Protocol.play(fileName));
                    } catch (IOException e) {
                        plugin.getLogger().warning("发送 PLAY 失败: " + e.getMessage());
                        incapable.add(target.getName());
                        continue;
                    }
                    ChatBar.send(target);
                }
                if (!incapable.isEmpty()) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "该玩家（" + String.join("、", incapable)
                            + "）无法收取音乐，原因可能是未安装对应的客户端模组或其他问题");
                }
                return true;
            }

            case "pause":
            case "resume":
            case "stop": {
                if (!checkControlAllowed(sender, perms, args.length >= 2 ? args[1] : null)) return true;
                List<Player> targets = resolveTargets(sender, args.length >= 2 ? args[1] : null);
                if (targets == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "找不到该玩家或该玩家不在线");
                    return true;
                }
                int type = "pause".equals(sub) ? Protocol.PAUSE : ("resume".equals(sub) ? Protocol.RESUME : Protocol.STOP);
                for (Player target : targets) {
                    if (!plugin.isCapable(target)) continue;
                    if (type == Protocol.STOP) plugin.transfers().cancel(target.getUniqueId());
                    try {
                        plugin.send(target, Protocol.control(type));
                    } catch (IOException e) {
                        plugin.getLogger().warning("发送控制包失败: " + e.getMessage());
                    }
                }
                return true;
            }

            case "seek": {
                if (!checkControlAllowed(sender, perms, args.length >= 3 ? args[2] : null)) return true;
                if (args.length < 2) {
                    sender.sendMessage(PREFIX + "用法: /ms seek <+10|-10|+30|-30|0:30> [玩家|@a]");
                    return true;
                }
                SeekSpec spec = parseSeek(args[1]);
                if (spec == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "无效的时间参数: " + args[1]);
                    return true;
                }
                List<Player> targets = resolveTargets(sender, args.length >= 3 ? args[2] : null);
                if (targets == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "找不到该玩家或该玩家不在线");
                    return true;
                }
                for (Player target : targets) {
                    if (!plugin.isCapable(target)) continue;
                    try {
                        plugin.send(target, Protocol.seek(spec.absolute, spec.millis));
                    } catch (IOException e) {
                        plugin.getLogger().warning("发送 SEEK 失败: " + e.getMessage());
                    }
                }
                return true;
            }

            case "list": {
                if (!checkPlayAllowed(sender, perms)) return true;
                List<String> names = plugin.library().names();
                if (names.isEmpty()) {
                    sender.sendMessage(PREFIX + "songs/ 目录暂无 MP3，把文件放进去即自动识别");
                } else {
                    sender.sendMessage(PREFIX + "可用音乐 (" + names.size() + "): " + String.join(", ", names));
                }
                return true;
            }

            case "st": {
                if (!perms.canChangeSwitch(sender)) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "你没有权限修改等级开关");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage(PREFIX + "用法: /ms st <player|vipplayer|vvipplayer|vvvipplayer|svipplayer> <true|false>");
                    return true;
                }
                String level = Permissions.canonical(args[1]);
                if (level == null) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "未知等级: " + args[1]);
                    return true;
                }
                if (!"true".equalsIgnoreCase(args[2]) && !"false".equalsIgnoreCase(args[2])) {
                    sender.sendMessage(PREFIX + ChatColor.RED + "开关值只能是 true 或 false");
                    return true;
                }
                boolean value = Boolean.parseBoolean(args[2]);
                perms.setSwitch(level, value);
                sender.sendMessage(PREFIX + "等级 " + level + " 已设为 " + value);
                return true;
            }

            case "reload": {
                if (!(sender instanceof Player) || sender.isOp()) {
                    plugin.library().refreshIfChanged();
                    sender.sendMessage(PREFIX + "已重新扫描 songs/ 目录");
                } else {
                    sender.sendMessage(PREFIX + ChatColor.RED + "仅 OP / 控制台可执行");
                }
                return true;
            }

            default:
                sender.sendMessage(PREFIX + ChatColor.RED + "未知子命令: " + sub);
                return true;
        }
    }

    private boolean checkPlayAllowed(CommandSender sender, Permissions perms) {
        if (perms.isAllowed(perms.getLevel(sender))) return true;
        sender.sendMessage(PREFIX + ChatColor.RED + "你的等级没有音乐指令权限");
        return false;
    }

    private boolean checkControlAllowed(CommandSender sender, Permissions perms, String targetArg) {
        if (!checkPlayAllowed(sender, perms)) return false;
        boolean selfOnly = targetArg == null
                || (sender instanceof Player && ((Player) sender).getName().equalsIgnoreCase(targetArg));
        if (selfOnly) return true;
        if (perms.canControlOthers(sender)) return true;
        sender.sendMessage(PREFIX + ChatColor.RED + "只有 1~4 级管理员可以控制他人或全服");
        return false;
    }

    /** 返回 null 表示找不到指定玩家 */
    private List<Player> resolveTargets(CommandSender sender, String arg) {
        if (arg == null || "@a".equalsIgnoreCase(arg)) {
            return new ArrayList<>(Bukkit.getOnlinePlayers());
        }
        Player p = Bukkit.getPlayerExact(arg);
        return p == null ? null : List.of(p);
    }

    private static SeekSpec parseSeek(String raw) {
        if (raw.startsWith("+") || raw.startsWith("-")) {
            try {
                long seconds = Long.parseLong(raw.substring(1));
                return new SeekSpec(false, seconds * 1000L);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        String[] parts = raw.split(":");
        if (parts.length == 2) {
            try {
                long minutes = Long.parseLong(parts[0]);
                long seconds = Long.parseLong(parts[1]);
                if (seconds < 0 || seconds >= 60) return null;
                return new SeekSpec(true, (minutes * 60 + seconds) * 1000L);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            return matching(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "play":
                if (args.length == 2) return matching(plugin.library().names(), args[1]);
                if (args.length == 3) return playerNames(args[2]);
                break;
            case "pause":
            case "resume":
            case "stop":
                if (args.length == 2) return playerNames(args[1]);
                break;
            case "seek":
                if (args.length == 2) return matching(List.of("+10", "-10", "+30", "-30"), args[1]);
                if (args.length == 3) return playerNames(args[2]);
                break;
            case "st":
                if (args.length == 2) return matching(List.of(Permissions.levels()), args[1]);
                if (args.length == 3) return matching(List.of("true", "false"), args[2]);
                break;
            default:
                break;
        }
        return out;
    }

    private List<String> playerNames(String prefix) {
        Set<String> names = new LinkedHashSet<>();
        names.add("@a");
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return matching(names, prefix);
    }

    private static List<String> matching(Iterable<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(java.util.Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(java.util.Locale.ROOT).startsWith(lower)) out.add(c);
        }
        return out;
    }

    private static final class SeekSpec {
        final boolean absolute;
        final long millis;

        SeekSpec(boolean absolute, long millis) {
            this.absolute = absolute;
            this.millis = millis;
        }
    }
}
