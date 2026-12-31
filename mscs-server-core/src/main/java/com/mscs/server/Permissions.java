package com.mscs.server;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * /ms st 的 5 个等级开关 + OP 判级。
 * 模组服没有 Bukkit 权限节点，OP（或控制台）视为 4 级，普通玩家视为 0 级；
 * 等级开关保存在 config/mscs/permissions.yml，由 OP 通过 /ms st 调整。
 */
public final class Permissions {
    private static final String[] LEVELS = {
            "player", "vipplayer", "vvipplayer", "vvvipplayer", "svipplayer"
    };

    private final File file;
    private final Map<String, Boolean> switches = new LinkedHashMap<>();

    public Permissions(File file) {
        this.file = file;
        for (String level : LEVELS) {
            switches.put(level, true);
        }
        load();
    }

    public static String[] levels() {
        return LEVELS.clone();
    }

    /** 把用户口语里的别名 / 拼写变体映射到规范标识 */
    public static String canonical(String raw) {
        if (raw == null) return null;
        switch (raw.toLowerCase(Locale.ROOT)) {
            case "player": return "player";
            case "vipplayer":
            case "vippayer": return "vipplayer";
            case "vvipplayer":
            case "vvip": return "vvipplayer";
            case "vvvipplayer":
            case "vvvip": return "vvvipplayer";
            case "svipplayer": return "svipplayer";
            default: return null;
        }
    }

    public void load() {
        if (!file.exists()) {
            save();
            return;
        }
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.equals("levels:")) continue;
                int colon = trimmed.indexOf(':');
                if (colon < 0) continue;
                String key = trimmed.substring(0, colon).trim();
                String value = trimmed.substring(colon + 1).trim();
                if (switches.containsKey(key) && ("true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value))) {
                    switches.put(key, Boolean.parseBoolean(value));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("无法读取 " + file, e);
        }
    }

    public void save() {
        StringBuilder sb = new StringBuilder("levels:\n");
        for (String level : LEVELS) {
            sb.append("  ").append(level).append(": ").append(switches.getOrDefault(level, true)).append('\n');
        }
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) {
                throw new IOException("无法创建目录 " + parent);
            }
            Files.write(file.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("无法保存 " + file, e);
        }
    }

    public boolean isAllowed(int level) {
        if (level < 0 || level >= LEVELS.length) return false;
        return Boolean.TRUE.equals(switches.get(LEVELS[level]));
    }

    public boolean setSwitch(String level, boolean value) {
        if (!switches.containsKey(level)) return false;
        switches.put(level, value);
        save();
        return true;
    }

    /** OP / 控制台视为 4 级，其余玩家 0 级 */
    public int getLevel(Actor actor) {
        return actor.isOp() ? 4 : 0;
    }

    /** 控制自己：只需对应等级开关为 true；控制他人/@a：限 1~4 级且开关为 true */
    public boolean canControlOthers(Actor actor) {
        int level = getLevel(actor);
        return level >= 1 && isAllowed(level);
    }

    /** /ms st 执行者：OP / 控制台 */
    public boolean canChangeSwitch(Actor actor) {
        return actor.isOp();
    }
}
