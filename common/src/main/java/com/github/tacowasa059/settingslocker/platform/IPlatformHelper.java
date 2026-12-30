package com.github.tacowasa059.settingslocker.platform;

import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

public interface IPlatformHelper {
    Path configDir();

    void send(ServerPlayer player, SyncAllMessage message);

    void send(ServerPlayer player, SyncOneMessage message);
}
