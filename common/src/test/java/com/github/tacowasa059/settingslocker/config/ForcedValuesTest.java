package com.github.tacowasa059.settingslocker.config;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ForcedValuesTest {
    private final Map<String, Integer> values = new HashMap<>(Map.of("fov", 70, "volume", 50));
    private final ForcedValues<String, Integer> forced = new ForcedValues<>(values::get, values::put);

    @Test
    void restoresOnlyForcedItems() {
        assertTrue(forced.apply(Map.of("fov", 90)));
        values.put("volume", 10); // 参加中の自分の変更
        assertTrue(forced.restore());
        assertEquals(Map.of("fov", 70, "volume", 10), values);
    }

    @Test
    void releasedItemIsRestoredAtOnceAndThenLeftAlone() {
        forced.apply(Map.of("fov", 90));
        forced.apply(Map.of());
        assertEquals(70, values.get("fov"));
        values.put("fov", 100);
        assertFalse(forced.restore());
        assertEquals(100, values.get("fov"));
    }

    @Test
    void reapplyingKeepsTheFirstOriginal() {
        forced.apply(Map.of("fov", 90));
        forced.apply(Map.of("fov", 80));
        forced.restore();
        assertEquals(70, values.get("fov"));
    }

    @Test
    void reportsNoChangeWhenNothingDiffers() {
        assertFalse(forced.apply(Map.of("fov", 70)));
        assertFalse(forced.restore());
    }
}
