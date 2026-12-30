package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.server.LockCommands;
import com.github.tacowasa059.settingslocker.server.ServerSettings;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;

public class SettingsLockerFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> LockCommands.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register(ServerSettings::load);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // 導入していないクライアントは制限できないので参加させない
            if (!ServerPlayNetworking.canSend(handler.player, FabricPlatformHelper.SYNC_ALL)) {
                handler.disconnect(Component.literal("This server requires the SettingsLocker mod."));
                return;
            }
            ServerSettings.onPlayerJoin(handler.player);
        });
    }
}
