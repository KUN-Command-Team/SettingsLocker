package com.github.tacowasa059.settingslocker.config;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** path -> (category -> value)。サーバーとクライアントはそれぞれ別のインスタンスを持つ。 */
public final class SettingsData {
    /** active: false で、参加時のメッセージを出さない */
    public static final String JOIN_MESSAGE = "settingslocker.joinMessage";
    /** active: false で、制限中の操作をしたときのメッセージを出さない */
    public static final String RESTRICTED_MESSAGE = "settingslocker.restrictedMessage";
    private static final Pattern NUMBER = Pattern.compile("-?\\d+(\\.\\d+)?");

    private final Map<String, Map<String, String>> entries = new LinkedHashMap<>();

    public SettingsData() {
    }

    public SettingsData(Map<String, Map<String, String>> source) {
        source.forEach((path, map) -> entries.put(path, new LinkedHashMap<>(map)));
    }

    /** 形式が違う項目は warn に渡して飛ばす。YAML 自体が壊れている場合は例外を投げる。 */
    public static SettingsData parse(Reader reader, Consumer<String> warn) {
        Object root = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
        SettingsData data = new SettingsData();
        if (root == null) {
            return data;
        }
        if (!(root instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("the top level must be a map of paths");
        }
        map.forEach((path, value) -> {
            if (!(value instanceof Map<?, ?> categories)) {
                warn.accept("ignored '" + path + "': expected indented entries such as 'unlock: false'");
                return;
            }
            Map<String, String> result = new LinkedHashMap<>();
            categories.forEach((category, v) -> {
                if (v != null) {
                    result.put(String.valueOf(category), String.valueOf(v));
                }
            });
            data.entries.put(String.valueOf(path), result);
        });
        return data;
    }

    public String toYaml() {
        DumperOptions options = new DumperOptions();
        options.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        options.setIndent(2);
        options.setPrettyFlow(true);
        return new Yaml(options).dump(entries);
    }

    public Map<String, Map<String, String>> entries() {
        return entries;
    }

    public Map<String, String> get(String path) {
        return entries.get(path);
    }

    public String get(String path, String category) {
        Map<String, String> map = entries.get(path);
        return map == null ? null : map.get(category);
    }

    /** unlock: false のとき true */
    public boolean isLocked(String path) {
        return isFalse(get(path, "unlock"));
    }

    /** active: false のとき true */
    public boolean isDisabled(String path) {
        return isFalse(get(path, "active"));
    }

    private static boolean isFalse(String value) {
        return value != null && !Boolean.parseBoolean(value);
    }

    public Set<String> pathsWith(String category) {
        Set<String> paths = new LinkedHashSet<>();
        entries.forEach((path, map) -> {
            if (map.containsKey(category)) {
                paths.add(path);
            }
        });
        return paths;
    }

    /** 数値の value を数値でない値で上書きしようとした場合は変更せず false */
    public boolean put(String path, String category, String value) {
        Map<String, String> map = entries.computeIfAbsent(path, k -> new LinkedHashMap<>());
        String old = map.get(category);
        if ("value".equalsIgnoreCase(category) && old != null
                && NUMBER.matcher(old).matches() && !NUMBER.matcher(value).matches()) {
            return false;
        }
        map.put(category, value);
        return true;
    }

    /** コマンドによる変更。key / value を指定したら同時にロックする。 */
    public boolean change(String path, String category, String value) {
        if (!put(path, category, value)) {
            return false;
        }
        if (category.equalsIgnoreCase("key") || category.equalsIgnoreCase("value")) {
            put(path, "unlock", "false");
        }
        return true;
    }
}
