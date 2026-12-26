package com.mscs.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;

/**
 * 应季彩蛋：春风十里报新年。
 *
 * 两个时间窗口会自动生效：
 * <ul>
 *   <li>元旦：12 月 29 日 至 1 月 4 日（1 月 1 日前后各三天）</li>
 *   <li>二月：1 月 27 日 至 2 月底（2 月整月，含 2 月前五天）</li>
 * </ul>
 *
 * 在窗口内进入服务器时会自动播放一次，音频同样从公开仓库的镜像站拉取。
 * 每个自然日只自动触发一次，记录写在 tmp/ 下。
 */
public final class SeasonalEgg {
    public static final String TRACK_ID = "spring_newyear";
    public static final String HINT = "[MSCS] 窗外传来一阵喜庆的歌声……";

    private static final String MARKER = "last_seasonal.txt";

    private final MusicClient client;

    public SeasonalEgg(MusicClient client) {
        this.client = client;
    }

    /** 元旦窗口：12/29 - 1/4 */
    public static boolean inNewYearWindow(LocalDate date) {
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();
        if (month == 12) return day >= 29;
        if (month == 1) return day <= 4;
        return false;
    }

    /** 二月窗口：1/27 起直到 2 月底 */
    public static boolean inSpringWindow(LocalDate date) {
        int month = date.getMonthValue();
        int day = date.getDayOfMonth();
        if (month == 1) return day >= 27;
        return month == 2;
    }

    /** 当天是否处于任意应季窗口 */
    public static boolean active(LocalDate date) {
        return inNewYearWindow(date) || inSpringWindow(date);
    }

    /** 当天对应的曲目标识 */
    public static String trackId(LocalDate date) {
        return TRACK_ID;
    }

    /**
     * 进入服务器时调用：若处于应季窗口且今天尚未自动播放，则拉取并播放。
     */
    public void onJoin() {
        LocalDate today = LocalDate.now();
        if (!active(today)) return;
        File marker = new File(client.library().getTmpDir(), MARKER);
        if (today.toString().equals(readMarker(marker))) return;
        writeMarker(marker, today.toString());
        client.playRemoteTrack(trackId(today), HINT);
    }

    private static String readMarker(File marker) {
        try {
            if (!marker.exists()) return "";
            return new String(Files.readAllBytes(marker.toPath()), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            return "";
        }
    }

    private static void writeMarker(File marker, String value) {
        try {
            File parent = marker.getParentFile();
            if (parent != null) parent.mkdirs();
            Files.write(marker.toPath(), value.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // 标记写入失败只会导致当天重复触发，不影响游戏
        }
    }
}
