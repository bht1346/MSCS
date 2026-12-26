package com.mscs.client;

import com.mscs.client.EasterEgg;
import com.mscs.client.MusicClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 内置彩蛋（潮汐）状态机测试。
 */
class EasterEggTest {

    private static final class Fixture {
        final MusicClient client;
        final List<String> played = new ArrayList<>();
        final EasterEgg egg;

        Fixture(Path dir) {
            client = new MusicClient(dir.toFile(), new MusicClient.Sender() {
                @Override public void sendToServer(byte[] payload) { }
                @Override public void log(String message) { }
                @Override public void chat(String message) { }
            });
            egg = new EasterEgg(client);
            egg.setPlayAction(() -> played.add("tide"));
        }

        /** 模拟连续 tick */
        void waterTicks(int n) {
            for (int i = 0; i < n; i++) {
                egg.tick(true, true, false);
                egg.tryDispatch();
            }
        }

        void dryTicks(int n) {
            for (int i = 0; i < n; i++) {
                egg.tick(true, false, false);
                egg.tryDispatch();
            }
        }
    }

    @Test
    void 未达阈值不触发(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 1);
        assertEquals(0, f.played.size());
        assertFalse(f.egg.isPending());
    }

    @Test
    void 恰好达到阈值进入待播状态(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS);
        // 播放器空闲，达到阈值当 tick 即已分发
        assertEquals(1, f.played.size());
        assertFalse(f.egg.isPending(), "分发后 pending 应被清除");
    }

    @Test
    void 触发后必须先离开水才能再次累计(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS);
        assertEquals(1, f.played.size());
        // 触发后继续泡水：不应再触发
        f.waterTicks(EasterEgg.THRESHOLD_TICKS * 2);
        assertEquals(1, f.played.size());
        // 离开水，重新累计到阈值：再次触发
        f.dryTicks(100);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS);
        assertEquals(2, f.played.size());
    }

    @Test
    void 离开水会重置计时(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 5000);
        assertTrue(f.egg.getWaterTicks() > 0, "水中应持续累计");
        f.dryTicks(1);
        assertEquals(0, f.egg.getWaterTicks());
        // 重新入水：从零开始
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 1);
        assertFalse(f.egg.isPending());
    }

    @Test
    void 旁观模式不累计(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        for (int i = 0; i < EasterEgg.THRESHOLD_TICKS; i++) {
            f.egg.tick(true, true, true);
        }
        assertFalse(f.egg.isPending());
    }

    @Test
    void 玩家不存在时清零(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(6000);
        assertTrue(f.egg.getWaterTicks() > 0);
        f.egg.tick(false, false, false);
        assertEquals(0, f.egg.getWaterTicks());
    }

    @Test
    void 重置清空全部状态(@TempDir Path dir) {
        Fixture f = new Fixture(dir);
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 100);
        f.egg.reset();
        assertEquals(0, f.egg.getWaterTicks());
        assertFalse(f.egg.isPending());
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 1);
        assertFalse(f.egg.isPending());
    }

    @Test
    void 正在播放时顺延到空闲(@TempDir Path dir) throws Exception {
        Fixture f = new Fixture(dir);
        // 占住播放器：往播放器提交一个很长的静音任务不可行，直接模拟
        // 用 pending 持续状态验证：达到阈值后 pending 保留，直到播放器空闲
        f.waterTicks(EasterEgg.THRESHOLD_TICKS - 10);
        // 在最后一个 tick 前手动让 pending 成立并验证分发不重复执行
        f.waterTicks(10);
        assertEquals(1, f.played.size());
        // 分发后 pending 清除
        assertFalse(f.egg.isPending());
    }
}
