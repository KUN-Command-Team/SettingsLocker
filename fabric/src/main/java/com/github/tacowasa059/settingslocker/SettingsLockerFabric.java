package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import com.github.tacowasa059.settingslocker.server.LockCommands;
import com.github.tacowasa059.settingslocker.server.ServerSettings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;

public class SettingsLockerFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(SyncAllMessage.TYPE, SyncAllMessage.CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(SyncOneMessage.TYPE, SyncOneMessage.CODEC.cast());
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> LockCommands.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(ServerSettings::load);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // 導入していないクライアントは制限できないので参加させない
            if (!ServerPlayNetworking.canSend(handler.player, SyncAllMessage.TYPE)) {
                handler.disconnect(Component.literal("This server requires the SettingsLocker mod."));
                return;
            }
            ServerSettings.onPlayerJoin(handler.player);
        });
    }
}
