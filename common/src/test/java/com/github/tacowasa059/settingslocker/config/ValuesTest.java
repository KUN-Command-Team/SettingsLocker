package com.github.tacowasa059.settingslocker.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ValuesTest {
    @Test
    void convertsToTheCurrentType() {
        assertEquals(true, OptionValues.parse(false, "TRUE"));
        assertEquals(13, OptionValues.parse(1, "12.6"));
        assertEquals(10.0, OptionValues.parse(0.5, "10"));
        assertEquals(TimeUnit.SECONDS, OptionValues.parse(TimeUnit.DAYS, "seconds"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "yes", "NaN", "Infinity"})
    void invalidTextGivesNull(String text) {
        assertNull(OptionValues.parse(true, text));
        assertNull(OptionValues.parse(1, text));
        assertNull(OptionValues.parse(1.0, text));
        assertNull(OptionValues.parse(TimeUnit.DAYS, text));
    }

    @Test
    void unsupportedTypeGivesNull() {
        assertNull(OptionValues.parse("device", "other"));
    }

    @ParameterizedTest
    @CsvSource({"Unknown,key.keyboard.unknown", "space,key.keyboard.space", "F5,key.keyboard.f5",
            "MouseLeft,key.mouse.left", "nothing,key.keyboard.unknown"})
    void keyNames(String name, String expected) {
        assertEquals(expected, KeyNames.toFullName(name));
    }

    @Test
    void debugKeysUseTheirOwnCategory() {
        SettingsData data = new SettingsData();
        data.put("key.debugF3+B", "unlock", "false");
        data.put("key.debugF3+C", "active", "false");
        assertTrue(DebugKeys.byKeyCode(66).isBlocked(data));
        assertTrue(DebugKeys.byKeyCode(67).isBlocked(data));
        assertFalse(DebugKeys.byKeyCode(72).isBlocked(data));
        assertNull(DebugKeys.byKeyCode(65));
    }
}
