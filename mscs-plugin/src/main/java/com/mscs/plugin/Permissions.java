package com.mscs.plugin;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * /ms st 的 5 个等级开关 + Bukkit 权限节点判级。
 * 权限节点 mscs.level.1 ~ .4 可与任意权限插件（LuckPerms 等）配合，
 * 不写死任何第三方权限插件 API，保证一个 jar 通用。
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
        switch (raw.toLowerCase(java.util.Locale.ROOT)) {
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
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection section = cfg.getConfigurationSection("levels");
        for (String level : LEVELS) {
            switches.put(level, section == null ? true : section.getBoolean(level, true));
        }
    }

    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (String level : LEVELS) {
            cfg.set("levels." + level, switches.getOrDefault(level, true));
        }
        try {
            cfg.save(file);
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

    /** 从高到低检查 mscs.level.N 权限节点，返回 0~4；OP/控制台视为 4 级 */
    public int getLevel(CommandSender sender) {
        if (!(sender instanceof Player) || sender.isOp()) {
            return 4;
        }
        for (int i = 4; i >= 1; i--) {
            if (sender.hasPermission("mscs.level." + i)) {
                return i;
            }
        }
        return 0;
    }

    /** 控制自己：只需对应等级开关为 true；控制他人/@a：限 1~4 级且开关为 true */
    public boolean canControlOthers(CommandSender sender) {
        int level = getLevel(sender);
        return level >= 1 && isAllowed(level);
    }

    /** /ms st 执行者：OP / 控制台 / 4 级管理员 */
    public boolean canChangeSwitch(CommandSender sender) {
        return !(sender instanceof Player) || sender.isOp() || getLevel(sender) == 4;
    }
}
