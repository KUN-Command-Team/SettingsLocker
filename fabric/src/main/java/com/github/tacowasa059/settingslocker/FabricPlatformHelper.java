package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import com.github.tacowasa059.settingslocker.platform.IPlatformHelper;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.nio.file.Path;

public class FabricPlatformHelper implements IPlatformHelper {
    static final ResourceLocation SYNC_ALL = new ResourceLocation(SettingsLocker.MOD_ID, "sync_all");
    static final ResourceLocation SYNC_ONE = new ResourceLocation(SettingsLocker.MOD_ID, "sync_one");

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void send(ServerPlayer player, SyncAllMessage message) {
        var buf = PacketByteBufs.create();
        message.write(buf);
        ServerPlayNetworking.send(player, SYNC_ALL, buf);
    }

    @Override
    public void send(ServerPlayer player, SyncOneMessage message) {
        var buf = PacketByteBufs.create();
        message.write(buf);
        ServerPlayNetworking.send(player, SYNC_ONE, buf);
    }
}
