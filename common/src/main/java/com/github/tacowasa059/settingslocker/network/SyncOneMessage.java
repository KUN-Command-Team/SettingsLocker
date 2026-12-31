package com.github.tacowasa059.settingslocker.network;

import com.github.tacowasa059.settingslocker.SettingsLocker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SyncOneMessage(String path, String category, String value) implements CustomPacketPayload {
    public static final Type<SyncOneMessage> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(SettingsLocker.MOD_ID, "sync_one"));
    public static final StreamCodec<FriendlyByteBuf, SyncOneMessage> CODEC =
            StreamCodec.ofMember(SyncOneMessage::write, SyncOneMessage::read);

    @Override
    public Type<SyncOneMessage> type() {
        return TYPE;
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(path);
        buf.writeUtf(category);
        buf.writeUtf(value);
    }

    public static SyncOneMessage read(FriendlyByteBuf buf) {
        return new SyncOneMessage(buf.readUtf(), buf.readUtf(), buf.readUtf());
    }
}
