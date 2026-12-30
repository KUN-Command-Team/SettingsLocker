package com.github.tacowasa059.settingslocker.config;

/** F3 との組み合わせキーと、設定ファイルのパス・判定する項目の対応。 */
public enum DebugKeys {
    HITBOXES(66, "key.debugF3+B", false),
    COPY_LOCATION(67, "key.debugF3+C", true),
    CHUNK_BORDERS(71, "key.debugF3+G", true),
    TOOLTIPS(72, "key.debugF3+H", false),
    COPY_DATA(73, "key.debugF3+I", true);

    public final int keyCode;
    public final String path;
    private final boolean usesActive;

    DebugKeys(int keyCode, String path, boolean usesActive) {
        this.keyCode = keyCode;
        this.path = path;
        this.usesActive = usesActive;
    }

    public boolean isBlocked(SettingsData data) {
        return usesActive ? data.isDisabled(path) : data.isLocked(path);
    }

    public static DebugKeys byKeyCode(int keyCode) {
        for (DebugKeys key : values()) {
            if (key.keyCode == keyCode) return key;
        }
        return null;
    }
}
