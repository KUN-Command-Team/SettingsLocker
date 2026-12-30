package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import com.github.tacowasa059.settingslocker.platform.IPlatformHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.PacketDistributor;

import java.nio.file.Path;

public class ForgePlatformHelper implements IPlatformHelper {
    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void send(ServerPlayer player, SyncAllMessage message) {
        ForgeNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    @Override
    public void send(ServerPlayer player, SyncOneMessage message) {
        ForgeNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
