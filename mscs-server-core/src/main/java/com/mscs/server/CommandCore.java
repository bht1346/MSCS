package com.mscs.server;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * /ms 指令与 Tab 补全的共享实现。
 * 平台只需把 CommandSourceStack 包装成 Actor，把参数数组交给 execute / suggest。
 */
public final class CommandCore {
    private static final String PREFIX = "[MSCS] ";
    private static final List<String> SUBCOMMANDS = List.of(
            "play", "pause", "resume", "stop", "seek", "list", "st", "reload"
    );

    private final MscsServer server;

    public CommandCore(MscsServer server) {
        this.server = server;
    }

    public void execute(Actor actor, String[] args) {
        if (args.length == 0) {
            actor.message(PREFIX + "用法: /ms <play|pause|resume|stop|seek|list|st|reload>");
            return;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        Permissions perms = server.permissions();

        switch (sub) {
            case "play" -> {
                if (!checkPlayAllowed(actor, perms)) return;
                if (args.length < 2) {
                    actor.message(PREFIX + "用法: /ms play <文件名> [玩家|@a]");
                    return;
                }
                String fileName = args[1];
                if (server.library().get(fileName) == null) {
                    actor.message(PREFIX + "songs/ 目录没有这首音乐: " + fileName);
                    return;
                }
                List<UUID> targets = resolveTargets(actor, args.length >= 3 ? args[2] : null);
                if (targets == null) {
                    actor.message(PREFIX + "找不到该玩家或该玩家不在线");
                    return;
                }
                try {
                    List<String> incapable = server.play(fileName, targets);
                    if (!incapable.isEmpty()) {
                        actor.message(PREFIX + "该玩家（" + String.join("、", incapable)
                                + "）无法收取音乐，原因可能是未安装对应的客户端模组或其他问题");
                    }
                    for (UUID uuid : targets) {
                        if (server.isCapable(uuid)) sendBar(uuid);
                    }
                } catch (IOException e) {
                    server.warn("发送 PLAY 失败: " + e.getMessage());
                }
            }

            case "pause", "resume", "stop" -> {
                if (!checkControlAllowed(actor, perms, args.length >= 2 ? args[1] : null)) return;
                List<UUID> targets = resolveTargets(actor, args.length >= 2 ? args[1] : null);
                if (targets == null) {
                    actor.message(PREFIX + "找不到该玩家或该玩家不在线");
                    return;
                }
                int type = "pause".equals(sub) ? Protocol.PAUSE
                        : ("resume".equals(sub) ? Protocol.RESUME : Protocol.STOP);
                try {
                    server.control(type, targets);
                } catch (IOException e) {
                    server.warn("发送控制包失败: " + e.getMessage());
                }
            }

            case "seek" -> {
                if (!checkControlAllowed(actor, perms, args.length >= 3 ? args[2] : null)) return;
                if (args.length < 2) {
                    actor.message(PREFIX + "用法: /ms seek <+10|-10|+30|-30|0:30> [玩家|@a]");
                    return;
                }
                SeekSpec spec = parseSeek(args[1]);
                if (spec == null) {
                    actor.message(PREFIX + "无效的时间参数: " + args[1]);
                    return;
                }
                List<UUID> targets = resolveTargets(actor, args.length >= 3 ? args[2] : null);
                if (targets == null) {
                    actor.message(PREFIX + "找不到该玩家或该玩家不在线");
                    return;
                }
                try {
                    server.seek(spec.absolute, spec.millis, targets);
                } catch (IOException e) {
                    server.warn("发送 SEEK 失败: " + e.getMessage());
                }
            }

            case "list" -> {
                if (!checkPlayAllowed(actor, perms)) return;
                List<String> names = server.library().names();
                if (names.isEmpty()) {
                    actor.message(PREFIX + "songs/ 目录暂无 MP3，把文件放进去即自动识别");
                } else {
                    actor.message(PREFIX + "可用音乐 (" + names.size() + "): " + String.join(", ", names));
                }
            }

            case "st" -> {
                if (!perms.canChangeSwitch(actor)) {
                    actor.message(PREFIX + "你没有权限修改等级开关");
                    return;
                }
                if (args.length < 3) {
                    actor.message(PREFIX + "用法: /ms st <player|vipplayer|vvipplayer|vvvipplayer|svipplayer> <true|false>");
                    return;
                }
                String level = Permissions.canonical(args[1]);
                if (level == null) {
                    actor.message(PREFIX + "未知等级: " + args[1]);
                    return;
                }
                if (!"true".equalsIgnoreCase(args[2]) && !"false".equalsIgnoreCase(args[2])) {
                    actor.message(PREFIX + "开关值只能是 true 或 false");
                    return;
                }
                boolean value = Boolean.parseBoolean(args[2]);
                perms.setSwitch(level, value);
                actor.message(PREFIX + "等级 " + level + " 已设为 " + value);
            }

            case "reload" -> {
                if (!actor.isOp()) {
                    actor.message(PREFIX + "仅 OP / 控制台可执行");
                    return;
                }
                server.library().refreshIfChanged();
                actor.message(PREFIX + "已重新扫描 songs/ 目录");
            }

            default -> actor.message(PREFIX + "未知子命令: " + sub);
        }
    }

    public List<String> suggest(Actor actor, String[] args) {
        if (args.length == 1) {
            return matching(SUBCOMMANDS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "play":
                if (args.length == 2) return matching(server.library().names(), args[1]);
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
                if (actor.isOp()) {
                    if (args.length == 2) return matching(List.of(Permissions.levels()), args[1]);
                    if (args.length == 3) return matching(List.of("true", "false"), args[2]);
                }
                break;
            default:
                break;
        }
        return List.of();
    }

    /** 平台可覆盖此方法以发送可点击聊天快捷条；默认发纯文本提示 */
    protected void sendBar(UUID uuid) {
        StringBuilder sb = new StringBuilder();
        for (MscsServer.Button b : MscsServer.barButtons()) {
            sb.append(b.label());
        }
        server.adapter().sendChat(uuid, sb.toString());
    }

    private boolean checkPlayAllowed(Actor actor, Permissions perms) {
        if (perms.isAllowed(perms.getLevel(actor))) return true;
        actor.message(PREFIX + "你的等级没有音乐指令权限");
        return false;
    }

    private boolean checkControlAllowed(Actor actor, Permissions perms, String targetArg) {
        if (!checkPlayAllowed(actor, perms)) return false;
        boolean selfOnly = targetArg == null
                || (actor.uuid() != null && actor.name().equalsIgnoreCase(targetArg));
        if (selfOnly) return true;
        if (perms.canControlOthers(actor)) return true;
        actor.message(PREFIX + "只有 OP 可以控制他人或全服");
        return false;
    }

    /** 返回 null 表示找不到指定玩家 */
    private List<UUID> resolveTargets(Actor actor, String arg) {
        if (arg == null || "@a".equalsIgnoreCase(arg)) {
            List<UUID> out = new ArrayList<>();
            for (ServerAdapter.PlayerInfo p : server.adapter().onlinePlayers()) out.add(p.uuid());
            return out;
        }
        for (ServerAdapter.PlayerInfo p : server.adapter().onlinePlayers()) {
            if (p.name().equalsIgnoreCase(arg)) return List.of(p.uuid());
        }
        return null;
    }

    private List<String> playerNames(String prefix) {
        Set<String> names = new LinkedHashSet<>();
        names.add("@a");
        for (ServerAdapter.PlayerInfo p : server.adapter().onlinePlayers()) names.add(p.name());
        return matching(names, prefix);
    }

    private static List<String> matching(Iterable<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String c : candidates) {
            if (c.toLowerCase(Locale.ROOT).startsWith(lower)) out.add(c);
        }
        return out;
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

    private static final class SeekSpec {
        final boolean absolute;
        final long millis;

        SeekSpec(boolean absolute, long millis) {
            this.absolute = absolute;
            this.millis = millis;
        }
    }
}
