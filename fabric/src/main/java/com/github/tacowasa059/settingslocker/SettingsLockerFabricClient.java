package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class SettingsLockerFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(FabricPlatformHelper.SYNC_ALL, (client, handler, buf, sender) -> {
            SyncAllMessage message = SyncAllMessage.read(buf);
            client.execute(() -> ClientSettings.receive(message));
        });
        ClientPlayNetworking.registerGlobalReceiver(FabricPlatformHelper.SYNC_ONE, (client, handler, buf, sender) -> {
            SyncOneMessage message = SyncOneMessage.read(buf);
            client.execute(() -> ClientSettings.receive(message));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientSettings.tick());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ClientSettings::onDisconnect));
    }
}
