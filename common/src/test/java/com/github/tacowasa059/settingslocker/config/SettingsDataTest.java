package com.github.tacowasa059.settingslocker.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SettingsDataTest {
    private static SettingsData parse(String yaml) {
        return SettingsData.parse(new StringReader(yaml), warning -> fail(warning));
    }

    @Test
    void parsesValuesAsStrings() {
        SettingsData data = parse("options.gamma:\n  unlock: false\n  value: 10\n");
        assertEquals("10", data.get("options.gamma", "value"));
        assertTrue(data.isLocked("options.gamma"));
        assertFalse(data.isDisabled("options.gamma"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "# only a comment\n"})
    void emptyFileGivesNoEntries(String yaml) {
        assertTrue(parse(yaml).entries().isEmpty());
    }

    @Test
    void skipsOnlyTheBrokenEntry() {
        List<String> warnings = new ArrayList<>();
        SettingsData data = SettingsData.parse(new StringReader("a: 1\nb:\nc:\n  unlock: false\n  key:\n"), warnings::add);
        assertEquals(2, warnings.size());
        assertEquals(Map.of("unlock", "false"), data.get("c"));
    }

    @Test
    void rejectsNonMapAndArbitraryTypes() {
        assertThrows(IllegalArgumentException.class, () -> parse("- a\n"));
        assertThrows(RuntimeException.class, () -> parse("a: !!java.net.URL [\"http://localhost\"]\n"));
    }

    @Test
    void missingPathIsNeitherLockedNorDisabled() {
        SettingsData data = new SettingsData();
        assertFalse(data.isLocked("nothing"));
        assertFalse(data.isDisabled("nothing"));
        assertNull(data.get("nothing", "value"));
    }

    @Test
    void changingKeyOrValueAlsoLocks() {
        SettingsData data = new SettingsData();
        data.change("key.jump", "key", "Unknown");
        data.change("options.fov", "value", "90");
        data.change("chat.editBox", "active", "false");
        assertTrue(data.isLocked("key.jump"));
        assertTrue(data.isLocked("options.fov"));
        assertFalse(data.isLocked("chat.editBox"));
    }

    @Test
    void numericValueRejectsText() {
        SettingsData data = parse("options.fov:\n  value: 70\n");
        assertFalse(data.change("options.fov", "value", "wide"));
        assertEquals("70", data.get("options.fov", "value"));
        assertFalse(data.isLocked("options.fov"));
    }

    @Test
    void yamlRoundTripKeepsOrder() {
        SettingsData data = parse("b:\n  unlock: false\na:\n  value: '1'\n");
        SettingsData again = parse(data.toYaml());
        assertEquals(data.entries(), again.entries());
        assertEquals(List.of("b", "a"), List.copyOf(again.entries().keySet()));
    }

    @Test
    void copyIsIndependent() {
        SettingsData data = parse("a:\n  unlock: true\n");
        SettingsData copy = new SettingsData(data.entries());
        copy.put("a", "unlock", "false");
        assertFalse(data.isLocked("a"));
    }

    @Test
    void bundledDefaultConfigIsValidAndLocksNothing() {
        SettingsData data = SettingsData.parse(new InputStreamReader(
                SettingsDataTest.class.getResourceAsStream("/data/settingslocker/settingslocker.yml"),
                StandardCharsets.UTF_8), warning -> fail(warning));
        assertFalse(data.entries().isEmpty());
        for (String path : data.entries().keySet()) {
            assertFalse(data.isLocked(path), path);
            assertFalse(data.isDisabled(path), path);
        }
    }
}
