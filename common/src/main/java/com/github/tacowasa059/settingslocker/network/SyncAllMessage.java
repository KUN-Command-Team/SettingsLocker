package com.github.tacowasa059.settingslocker.network;

import net.minecraft.network.FriendlyByteBuf;

import java.util.LinkedHashMap;
import java.util.Map;

public record SyncAllMessage(Map<String, Map<String, String>> entries) {
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entries.size());
        entries.forEach((path, map) -> {
            buf.writeUtf(path);
            buf.writeVarInt(map.size());
            map.forEach((category, value) -> {
                buf.writeUtf(category);
                buf.writeUtf(value);
            });
        });
    }

    public static SyncAllMessage read(FriendlyByteBuf buf) {
        Map<String, Map<String, String>> entries = new LinkedHashMap<>();
        int size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            String path = buf.readUtf();
            int count = buf.readVarInt();
            Map<String, String> map = new LinkedHashMap<>();
            for (int j = 0; j < count; j++) {
                map.put(buf.readUtf(), buf.readUtf());
            }
            entries.put(path, map);
        }
        return new SyncAllMessage(entries);
    }
}
