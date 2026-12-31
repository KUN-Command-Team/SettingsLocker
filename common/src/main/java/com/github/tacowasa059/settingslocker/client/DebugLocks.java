package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.config.ForcedValues;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.ResourceKey;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * F1 / F3 / F3+B / F3+G / F3+H の固定。版ごとの差はここに集める。
 * <p>
 * デバッグ表示は、キー・設定画面・プロファイルなど変える方法が複数あるので、
 * プレイヤーの保存内容は書き換えず、実際に表示する項目の一覧の側で固定する。
 */
public final class DebugLocks {
    private static final ForcedValues<String, Boolean> FORCED = new ForcedValues<>(DebugLocks::get, DebugLocks::set);
    private static final String[] PATHS = {"key.debugF1", "key.debugF3", "key.debugF3+H"};
    /** 固定中の項目 -> 表示するか */
    private static final Map<ResourceKey<DebugScreenEntry>, Boolean> ENTRIES = new LinkedHashMap<>();
    private static boolean overlayLocked;

    static void apply(SettingsData data) {
        Map<String, Boolean> wanted = new HashMap<>();
        for (String path : PATHS) {
            String value = data.get(path, "value");
            if (value != null && data.isLocked(path)) wanted.put(path, Boolean.parseBoolean(value));
        }
        FORCED.apply(wanted);

        overlayLocked = data.isLocked("key.debugF3");
        pin(DebugScreenEntries.ENTITY_HITBOXES, data.isLocked("key.debugF3+B"), data.get("key.debugF3+B", "value"));
        pin(DebugScreenEntries.CHUNK_BORDERS, data.isDisabled("key.debugF3+G"), data.get("key.debugF3+G", "value"));
        rebuild();
    }

    /** 値の指定がなければ、固定した時点の状態を保つ */
    private static void pin(ResourceKey<DebugScreenEntry> entry, boolean locked, String value) {
        if (!locked) {
            ENTRIES.remove(entry);
        } else if (value != null) {
            ENTRIES.put(entry, Boolean.parseBoolean(value));
        } else {
            ENTRIES.putIfAbsent(entry, Minecraft.getInstance().debugEntries.isCurrentlyEnabled(entry));
        }
    }

    /** 表示する項目の一覧を作り直した直後に呼ぶ */
    public static void filter(List<ResourceKey<DebugScreenEntry>> enabled, boolean overlayVisible) {
        if (overlayLocked && !overlayVisible) {
            // 当たり判定とチャンク境界は別の設定で扱う。それ以外は「常に表示」にしていても出さない
            enabled.removeIf(entry -> !entry.equals(DebugScreenEntries.ENTITY_HITBOXES)
                    && !entry.equals(DebugScreenEntries.CHUNK_BORDERS));
        }
        ENTRIES.forEach((entry, shown) -> {
            enabled.remove(entry);
            if (shown) enabled.add(entry);
        });
    }

    static void enforce() {
        FORCED.enforce();
    }

    static void restore() {
        FORCED.restore();
        overlayLocked = false;
        ENTRIES.clear();
        rebuild();
    }

    private static void rebuild() {
        Minecraft.getInstance().debugEntries.rebuildCurrentList();
    }

    private static boolean get(String path) {
        Minecraft minecraft = Minecraft.getInstance();
        return switch (path) {
            case "key.debugF1" -> minecraft.gui.hud.isHidden();
            case "key.debugF3" -> minecraft.debugEntries.isOverlayVisible();
            default -> minecraft.options.advancedItemTooltips;
        };
    }

    private static void set(String path, boolean value) {
        Minecraft minecraft = Minecraft.getInstance();
        DebugScreenEntryList entries = minecraft.debugEntries;
        switch (path) {
            case "key.debugF1" -> {
                if (minecraft.gui.hud.isHidden() != value) minecraft.gui.hud.toggle();
            }
            case "key.debugF3" -> entries.setOverlayVisible(value);
            default -> minecraft.options.advancedItemTooltips = value;
        }
    }
}
