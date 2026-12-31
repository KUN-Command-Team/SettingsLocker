package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.SimpleChannel;

final class ForgeNetwork {
    static final SimpleChannel CHANNEL = ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(SettingsLocker.MOD_ID, "main"))
            .networkProtocolVersion(1)
            .simpleChannel();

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
