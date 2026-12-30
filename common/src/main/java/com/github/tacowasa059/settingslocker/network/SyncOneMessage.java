package com.github.tacowasa059.settingslocker.network;

import net.minecraft.network.FriendlyByteBuf;

public record SyncOneMessage(String path, String category, String value) {
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(path);
        buf.writeUtf(category);
        buf.writeUtf(value);
    }

    public static SyncOneMessage read(FriendlyByteBuf buf) {
        return new SyncOneMessage(buf.readUtf(), buf.readUtf(), buf.readUtf());
    }
}
