package com.github.tacowasa059.settingslocker.config;

import java.util.Locale;
import java.util.Map;

/**
 * 旧版の「グラフィック」(options.graphics) を、1.21.11 で分割された項目に対応させる。
 * 対応はバニラが options.txt の移行に使う OptionsGraphicsModeSplitFix のとおり。
 */
public final class GraphicsSplit {
    public static final String PATH = "options.graphics";

    private GraphicsSplit() {
    }

    /** 固定する項目と値。知らない値なら空 */
    public static Map<String, String> of(String value) {
        if (value == null) return Map.of();
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "fast" -> items("false", "5", "false", "false");
            case "fancy" -> items("true", "10", "true", "false");
            case "fabulous" -> items("true", "10", "true", "true");
            default -> Map.of();
        };
    }

    /** options.graphics を固定したときに、操作できなくするウィジェット */
    public static boolean covers(String key) {
        // プリセットはまとめて書き換えるので一緒に止める
        return key.equals("options.graphics.preset") || of("fast").containsKey(key);
    }

    private static Map<String, String> items(String leaves, String weather, String vignette, String transparency) {
        return Map.of("options.cutoutLeaves", leaves, "options.weatherRadius", weather,
                "options.vignette", vignette, "options.improvedTransparency", transparency);
    }
}
