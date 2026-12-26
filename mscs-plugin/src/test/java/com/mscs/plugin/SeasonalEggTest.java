package com.mscs.client;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 应季彩蛋时间窗口测试。
 */
class SeasonalEggTest {

    private static void assertIn(LocalDate date) {
        assertTrue(SeasonalEgg.active(date), date + " 应处于应季窗口");
    }

    private static void assertOut(LocalDate date) {
        assertFalse(SeasonalEgg.active(date), date + " 不应处于应季窗口");
    }

    @Test
    void 元旦窗口前后各三天() {
        assertIn(LocalDate.of(2026, 12, 29));
        assertIn(LocalDate.of(2026, 12, 30));
        assertIn(LocalDate.of(2026, 12, 31));
        assertIn(LocalDate.of(2027, 1, 1));
        assertIn(LocalDate.of(2027, 1, 2));
        assertIn(LocalDate.of(2027, 1, 3));
        assertIn(LocalDate.of(2027, 1, 4));
    }

    @Test
    void 元旦窗口之外不生效() {
        assertOut(LocalDate.of(2026, 12, 28));
        assertOut(LocalDate.of(2027, 1, 5));
        assertOut(LocalDate.of(2027, 6, 1));
    }

    @Test
    void 二月整月加前五天() {
        assertIn(LocalDate.of(2027, 1, 27));  // 二月前五天
        assertIn(LocalDate.of(2027, 1, 28));
        assertIn(LocalDate.of(2027, 1, 29));
        assertIn(LocalDate.of(2027, 1, 30));
        assertIn(LocalDate.of(2027, 1, 31));
        assertIn(LocalDate.of(2027, 2, 1));
        assertIn(LocalDate.of(2027, 2, 14));
        assertIn(LocalDate.of(2027, 2, 28));
    }

    @Test
    void 二月窗口之外不生效() {
        assertOut(LocalDate.of(2027, 1, 26));
        assertOut(LocalDate.of(2027, 3, 1));
    }

    @Test
    void 闰年二月二十九日同样生效() {
        assertIn(LocalDate.of(2028, 2, 29));
        assertOut(LocalDate.of(2028, 3, 1));
    }
}
