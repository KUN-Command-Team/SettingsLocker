package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.SettingsLocker;
import com.github.tacowasa059.settingslocker.config.ForcedValues;
import com.github.tacowasa059.settingslocker.config.OptionValues;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.github.tacowasa059.settingslocker.mixin.OptionInstanceAccessor;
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
        Map<OptionInstance<?>, Object> wanted = new HashMap<>();
        options(options).forEach((path, option) -> {
            String text = data.get(path, "value");
            if (text == null || !data.isLocked(path)) return;
            Object value = OptionValues.parse(option.get(), text);
            if (value == null) {
                SettingsLocker.LOG.warn("{}: '{}' is not a valid value", path, text);
            } else {
                wanted.put(option, value);
            }
        });
        if (FORCED.apply(wanted)) save(options);
    }

    static void enforce() {
        if (FORCED.enforce()) save(Minecraft.getInstance().options);
    }

    static void restore() {
        if (FORCED.restore()) save(Minecraft.getInstance().options);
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
