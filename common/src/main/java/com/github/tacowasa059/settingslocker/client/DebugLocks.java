package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.config.ForcedValues;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.github.tacowasa059.settingslocker.mixin.DebugScreenOverlayAccessor;
import com.github.tacowasa059.settingslocker.mixin.DebugRendererAccessor;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

/** F1 / F3 / F3+B / F3+H の状態の固定と復元。版ごとの差はここに集める。 */
final class DebugLocks {
    private static final ForcedValues<String, Boolean> FORCED = new ForcedValues<>(DebugLocks::get, DebugLocks::set);
    private static final String[] PATHS = {"key.debugF1", "key.debugF3", "key.debugF3+B", "key.debugF3+H"};

    static void apply(SettingsData data) {
        Map<String, Boolean> wanted = new HashMap<>();
        for (String path : PATHS) {
            String value = data.get(path, "value");
            if (value != null && data.isLocked(path)) wanted.put(path, Boolean.parseBoolean(value));
        }
        // F3+G は操作の禁止が active: false なので、値の固定も同じ指定で判定する
        String borders = data.get("key.debugF3+G", "value");
        if (borders != null && data.isDisabled("key.debugF3+G")) {
            wanted.put("key.debugF3+G", Boolean.parseBoolean(borders));
        }
        FORCED.apply(wanted);
    }

    static void enforce() {
        FORCED.enforce();
    }

    static void restore() {
        FORCED.restore();
    }

    private static boolean get(String path) {
        Minecraft minecraft = Minecraft.getInstance();
        return switch (path) {
            case "key.debugF1" -> minecraft.options.hideGui;
            case "key.debugF3" -> ((DebugScreenOverlayAccessor) minecraft.getDebugOverlay()).settingslocker$isShown();
            case "key.debugF3+B" -> minecraft.getEntityRenderDispatcher().shouldRenderHitBoxes();
            case "key.debugF3+G" -> ((DebugRendererAccessor) minecraft.debugRenderer).settingslocker$chunkBorders();
            default -> minecraft.options.advancedItemTooltips;
        };
    }

    private static void set(String path, boolean value) {
        Minecraft minecraft = Minecraft.getInstance();
        switch (path) {
            case "key.debugF1" -> minecraft.options.hideGui = value;
            case "key.debugF3" -> {
                if (get(path) != value) minecraft.getDebugOverlay().toggleOverlay();
            }
            case "key.debugF3+B" -> minecraft.getEntityRenderDispatcher().setRenderHitBoxes(value);
            case "key.debugF3+G" -> {
                if (get(path) != value) minecraft.debugRenderer.switchRenderChunkborder();
            }
            default -> minecraft.options.advancedItemTooltips = value;
        }
    }
}
