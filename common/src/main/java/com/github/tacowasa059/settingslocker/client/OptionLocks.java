package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.SettingsLocker;
import com.github.tacowasa059.settingslocker.config.ForcedValues;
import com.github.tacowasa059.settingslocker.config.GraphicsSplit;
import com.github.tacowasa059.settingslocker.config.OldNames;
import com.github.tacowasa059.settingslocker.config.OptionValues;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.github.tacowasa059.settingslocker.mixin.OptionInstanceAccessor;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** バニラの OptionInstance を見出しの翻訳キーで引いて、値を固定・復元する。 */
public final class OptionLocks {
    private static final ForcedValues<OptionInstance<?>, Object> FORCED = new ForcedValues<>(OptionInstance::get, OptionLocks::set);
    private static GraphicsPreset presetBefore;

    /** 設定ファイルのパス -> オプション */
    public static Map<String, OptionInstance<?>> options(Options options) {
        Map<String, OptionInstance<?>> result = new LinkedHashMap<>();
        for (Field field : Options.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            Object value;
            try {
                field.setAccessible(true);
                value = field.get(options);
            } catch (ReflectiveOperationException | RuntimeException e) {
                SettingsLocker.LOG.warn("Cannot read option field {}", field.getName(), e);
                continue;
            }
            if (value instanceof OptionInstance<?> option) {
                add(result, option);
            } else if (value instanceof Map<?, ?> map) {
                map.values().forEach(v -> {
                    if (v instanceof OptionInstance<?> option) add(result, option);
                });
            }
        }
        // 見出しがキー名と同じ 2 項目は、従来のパス名を使う
        result.put("key.sneak.toggle", options.toggleCrouch());
        result.put("key.sprint.toggle", options.toggleSprint());
        return result;
    }

    private static void add(Map<String, OptionInstance<?>> result, OptionInstance<?> option) {
        if (((OptionInstanceAccessor) (Object) option).settingslocker$getCaption().getContents() instanceof TranslatableContents contents) {
            result.put(contents.getKey(), option);
        }
    }

    static void apply(SettingsData data) {
        Options options = Minecraft.getInstance().options;
        Map<String, String> graphics = data.isLocked(GraphicsSplit.PATH)
                ? GraphicsSplit.of(data.get(GraphicsSplit.PATH, "value")) : Map.of();
        if (data.isLocked(GraphicsSplit.PATH) && graphics.isEmpty() && data.get(GraphicsSplit.PATH, "value") != null) {
            SettingsLocker.LOG.warn("{}: '{}' is not a valid value", GraphicsSplit.PATH, data.get(GraphicsSplit.PATH, "value"));
        }
        Map<OptionInstance<?>, Object> wanted = new HashMap<>();
        options(options).forEach((path, option) -> {
            // 項目ごとの指定があれば、options.graphics より優先する
            String text = data.isLocked(path) ? data.get(path, "value") : null;
            if (text == null) text = graphics.get(path);
            if (text == null && data.isLocked(OldNames.of(path))) text = data.get(OldNames.of(path), "value");
            if (text == null) return;
            // プリセットは他の約 20 項目を書き換えるため、個別の固定と奪い合い、復元もできない
            if (option == options.graphicsPreset()) {
                SettingsLocker.LOG.warn("{}: forcing a value is not supported. Force the individual options instead", path);
                return;
            }
            Object value = OptionValues.parse(option.get(), text);
            if (value == null) {
                SettingsLocker.LOG.warn("{}: '{}' is not a valid value", path, text);
            } else {
                wanted.put(option, value);
            }
        });
        GraphicsPreset before = options.graphicsPreset().get();
        boolean changed = FORCED.apply(wanted);
        // 固定した項目の影響でプリセット表示が Custom になった分は、退出時に戻す
        if (presetBefore == null && before != GraphicsPreset.CUSTOM
                && options.graphicsPreset().get() == GraphicsPreset.CUSTOM) {
            presetBefore = before;
        }
        if (changed) save(options);
    }

    static void enforce() {
        if (FORCED.enforce()) save(Minecraft.getInstance().options);
    }

    static void restore() {
        Options options = Minecraft.getInstance().options;
        boolean changed = FORCED.restore();
        if (presetBefore != null) {
            // set() はプリセットの内容を適用してしまうので、表示の値だけを戻す
            ((OptionInstanceAccessor) (Object) options.graphicsPreset()).settingslocker$setRawValue(presetBefore);
            presetBefore = null;
            changed = true;
        }
        if (changed) save(options);
    }

    @SuppressWarnings("unchecked")
    private static <T> void set(OptionInstance<T> option, Object value) {
        option.set((T) value);
    }

    private static void save(Options options) {
        options.save();
        options.broadcastOptions();
    }
}
