package com.github.tacowasa059.settingslocker.config;

import java.util.Map;

/** 版が上がって名前だけ変わった項目。以前の設定ファイルの書き方も効くようにする。 */
public final class OldNames {
    private static final Map<String, String> OLD_BY_CURRENT = Map.of("options.invertMouseY", "options.invertMouse");

    private OldNames() {
    }

    /** 以前の名前がなければ、そのまま返す */
    public static String of(String current) {
        return OLD_BY_CURRENT.getOrDefault(current, current);
    }
}
