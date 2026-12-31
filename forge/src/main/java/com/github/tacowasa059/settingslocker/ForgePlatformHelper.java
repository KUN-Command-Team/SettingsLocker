package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.platform.IPlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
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
    public void send(ServerPlayer player, CustomPacketPayload message) {
        ForgeNetwork.CHANNEL.send(message, PacketDistributor.PLAYER.with(player));
    }
}
