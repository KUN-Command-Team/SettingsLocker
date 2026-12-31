package com.github.tacowasa059.settingslocker.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GraphicsSplitTest {
    /** 対応はバニラの OptionsGraphicsModeSplitFix のとおり */
    @ParameterizedTest
    @CsvSource({"fast,false,5,false,false", "FANCY,true,10,true,false", "fabulous,true,10,true,true"})
    void splitsTheOldGraphicsValue(String value, String leaves, String weather, String vignette, String transparency) {
        assertEquals(Map.of("options.cutoutLeaves", leaves, "options.weatherRadius", weather,
                "options.vignette", vignette, "options.improvedTransparency", transparency), GraphicsSplit.of(value));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "custom", "ultra"})
    void unknownValuesForceNothing(String value) {
        assertTrue(GraphicsSplit.of(value).isEmpty());
    }
}
