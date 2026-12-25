package com.mscs.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 客户端 config/ms 本地曲库。
 * 根目录只放 *.mp3 与 说明.txt；tmp/ 可见且整体排除，用于单槽位缓冲。
 */
public final class LocalLibrary {
    private static final String README_TEXT =
            "把你想听的 MP3 放进这个目录，游戏会自动识别，无需注册或重启。\n" +
            "用 /ms play <文件名> 播放指定音乐（可按 Tab 补全）。\n" +
            "播放服务器自定义音乐时，临时缓冲会放在 tmp/current_cache.tmp，播完自动清理，不用管也别改名。\n" +
            "除 MP3 外的其他文件请放 tmp/ 目录。\n";

    private final File dir;
    private final File tmpDir;
    private final File bufferFile;

    public LocalLibrary(File gameDir) {
        this.dir = new File(new File(gameDir, "config"), "ms");
        this.tmpDir = new File(dir, "tmp");
        this.bufferFile = new File(tmpDir, "current_cache.tmp");
        ensureDirs();
    }

    private void ensureDirs() {
        dir.mkdirs();
        tmpDir.mkdirs(); // 可见普通目录，非隐藏
        File readme = new File(dir, "说明.txt");
        if (!readme.exists()) {
            try {
                Files.write(readme.toPath(), README_TEXT.getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {
                // 不影响播放
            }
        }
    }

    public File getDir() { return dir; }
    public File getTmpDir() { return tmpDir; }
    public File getBufferFile() { return bufferFile; }

    /** 只扫根目录一层 *.mp3，不递归，自动排除 tmp/ 与其他扩展名 */
    public Map<String, File> scan() {
        Map<String, File> found = new LinkedHashMap<>();
        File[] files = dir.listFiles();
        if (files != null) {
            for (File f : files) {
                if (!f.isFile()) continue;
                String name = f.getName();
                if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".mp3")) continue;
                String id = name.substring(0, name.length() - 4);
                if (!id.isEmpty()) found.put(id, f);
            }
        }
        return Collections.unmodifiableMap(found);
    }

    public File find(String fileName) {
        return scan().get(fileName);
    }
}
