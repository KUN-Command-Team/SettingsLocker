package com.github.tacowasa059.settingslocker.network;

import com.github.tacowasa059.settingslocker.SettingsLocker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

public record SyncAllMessage(Map<String, Map<String, String>> entries) implements CustomPacketPayload {
    public static final Type<SyncAllMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SettingsLocker.MOD_ID, "sync_all"));
    public static final StreamCodec<FriendlyByteBuf, SyncAllMessage> CODEC =
            StreamCodec.ofMember(SyncAllMessage::write, SyncAllMessage::read);

    @Override
    public Type<SyncAllMessage> type() {
        return TYPE;
    }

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
