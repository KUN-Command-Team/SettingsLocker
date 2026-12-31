package com.github.tacowasa059.settingslocker.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** 強制した項目だけ元の値を覚えて、強制が解けたら戻す。それ以外の項目には触らない。 */
public final class ForcedValues<K, V> {
    private final Function<K, V> get;
    private final BiConsumer<K, V> set;
    private final Map<K, V> originals = new LinkedHashMap<>();
    private final Map<K, V> forced = new LinkedHashMap<>();

    public ForcedValues(Function<K, V> get, BiConsumer<K, V> set) {
        this.get = get;
        this.set = set;
    }

    /** wanted が今の強制内容の全体。値を書き換えた場合は true */
    public boolean apply(Map<K, V> wanted) {
        boolean changed = false;
        List<K> released = new ArrayList<>(originals.keySet());
        released.removeAll(wanted.keySet());
        for (K key : released) {
            changed |= write(key, originals.remove(key));
        }
        forced.clear();
        for (Map.Entry<K, V> entry : wanted.entrySet()) {
            K key = entry.getKey();
            if (!originals.containsKey(key)) {
                originals.put(key, get.apply(key));
            }
            if (write(key, entry.getValue())) changed = true;
            // ゲーム側が範囲内に丸めた場合は、その値を強制値にする
            forced.put(key, get.apply(key));
        }
        return changed;
    }

    /** 他の操作で書き換えられた強制中の値を戻す。戻した場合は true */
    public boolean enforce() {
        boolean changed = false;
        for (Map.Entry<K, V> entry : forced.entrySet()) {
            changed |= write(entry.getKey(), entry.getValue());
        }
        return changed;
    }

    public boolean restore() {
        return apply(Map.of());
    }

    private boolean write(K key, V value) {
        if (Objects.equals(get.apply(key), value)) return false;
        set.accept(key, value);
        return true;
    }
}
