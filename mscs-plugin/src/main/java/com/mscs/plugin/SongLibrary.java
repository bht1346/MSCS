package com.mscs.plugin;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 自动扫描 songs/ 根目录一层 *.mp3。
 * 文件名（去 .mp3）即曲目名，不维护任何清单文件、编号或元数据表。
 */
public final class SongLibrary {
    private final File dir;
    private volatile Map<String, File> songs = Collections.emptyMap();
    private volatile long lastSignature = -1L;

    public SongLibrary(File dir) {
        this.dir = dir;
    }

    public File getDirectory() {
        return dir;
    }

    /** 检测目录变动并按需重载；返回是否发生了重载 */
    public boolean refreshIfChanged() {
        long sig = signature();
        if (sig == lastSignature) {
            return false;
        }
        lastSignature = sig;
        Map<String, File> found = new LinkedHashMap<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.isFile() || !f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".mp3")) {
                    continue;
                }
                String name = f.getName();
                String id = name.substring(0, name.length() - 4);
                if (!id.isEmpty()) {
                    found.put(id, f);
                }
            }
        }
        songs = Collections.unmodifiableMap(found);
        return true;
    }

    public Map<String, File> all() {
        return songs;
    }

    public File get(String fileName) {
        return songs.get(fileName);
    }

    public List<String> names() {
        return List.copyOf(songs.keySet());
    }

    private long signature() {
        long sig = 0;
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.isFile() || !f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".mp3")) {
                    continue;
                }
                sig = sig * 31 + f.getName().hashCode() * 31L + f.length() * 131L + f.lastModified();
            }
        }
        return sig;
    }
}
