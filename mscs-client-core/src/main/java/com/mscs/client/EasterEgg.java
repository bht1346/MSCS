package com.mscs.client;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * 内置彩蛋：潮汐。
 *
 * 当玩家在完整的水源中（眼睛处于水中）持续停留 15 分钟以上，
 * 播放器空闲时会响起一段内置的背景音乐。旁观模式不计时，
 * 离开水会重置计时，每次触发后需要重新离开并再次进入水源。
 *
 * 触发条件不属于公开文档内容，介绍中只提及存在彩蛋。
 */
public final class EasterEgg {
    public static final String ASSET_PATH = "/assets/mscs/easter_egg/tide.mp3";
    public static final String HINT = "[MSCS] 远处传来了潮汐声……";

    /** 需要连续在水中停留的 tick 数：15 分钟 * 60 秒 * 20 tick */
    public static final int THRESHOLD_TICKS = 15 * 60 * 20;

    private final MusicClient client;
    private Runnable playAction = this::playInternal;

    private long waterTicks;
    private boolean pending;
    private boolean needLeaveWater;

    public EasterEgg(MusicClient client) {
        this.client = client;
    }

    /** 仅供测试注入播放动作 */
    void setPlayAction(Runnable action) {
        this.playAction = action;
    }

    /**
     * 每 tick 由模组端调用一次。
     *
     * @param alive       玩家存活且存在
     * @param eyeInWater  眼睛是否处于水中（完整水源）
     * @param spectator   是否处于旁观模式
     */
    public void tick(boolean alive, boolean eyeInWater, boolean spectator) {
        if (!alive) {
            softReset();
            return;
        }
        if (spectator) {
            waterTicks = 0;
            return;
        }
        if (!eyeInWater) {
            waterTicks = 0;
            needLeaveWater = false;
            return;
        }
        if (needLeaveWater) {
            return; // 已触发过一次，须先离开水才能再次累计
        }
        waterTicks++;
        if (waterTicks >= THRESHOLD_TICKS) {
            pending = true;
        }
    }

    /**
     * 每 tick 末由模组端调用：待播放器空闲时分发彩蛋播放。
     * 正在收发或播放服务器音乐时不会打断，而是顺延到空闲。
     */
    public void tryDispatch() {
        if (!pending) return;
        MusicPlayer player = client.player();
        if (player.isPlaying() || player.isPaused()) return;
        pending = false;
        waterTicks = 0;
        needLeaveWater = true;
        playAction.run();
    }

    /** 断开连接或切换世界时清空全部进度 */
    public void reset() {
        softReset();
        pending = false;
        needLeaveWater = false;
    }

    private void softReset() {
        waterTicks = 0;
    }

    public long getWaterTicks() {
        return waterTicks;
    }

    public boolean isPending() {
        return pending;
    }

    private void playInternal() {
        try {
            File tmp = client.library().getTmpDir();
            tmp.mkdirs();
            File out = new File(tmp, "tide_hidden.mp3");
            try (InputStream in = EasterEgg.class.getResourceAsStream(ASSET_PATH)) {
                if (in == null) {
                    client.notifyLog("内置彩蛋音乐缺失: " + ASSET_PATH);
                    return;
                }
                Files.copy(in, out.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            client.notifyChat(HINT);
            client.player().play(out, 0);
        } catch (IOException e) {
            client.notifyLog("播放彩蛋音乐失败: " + e.getMessage());
        }
    }
}
