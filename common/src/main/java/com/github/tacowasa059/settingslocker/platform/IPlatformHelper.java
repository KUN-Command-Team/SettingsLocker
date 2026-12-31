package com.github.tacowasa059.settingslocker.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

public interface IPlatformHelper {
    Path configDir();

    void send(ServerPlayer player, CustomPacketPayload message);
}
