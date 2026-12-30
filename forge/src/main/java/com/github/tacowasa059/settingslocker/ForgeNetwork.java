package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

final class ForgeNetwork {
    private static final String VERSION = "1";
    static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(SettingsLocker.MOD_ID, "settings_locker_channel"),
            () -> VERSION, VERSION::equals, VERSION::equals);

    static void register() {
        CHANNEL.messageBuilder(SyncAllMessage.class, 0)
                .encoder(SyncAllMessage::write)
                .decoder(SyncAllMessage::read)
                .consumerMainThread((message, context) -> ClientSettings.receive(message))
                .add();
        CHANNEL.messageBuilder(SyncOneMessage.class, 1)
                .encoder(SyncOneMessage::write)
                .decoder(SyncOneMessage::read)
                .consumerMainThread((message, context) -> ClientSettings.receive(message))
                .add();
    }
}
