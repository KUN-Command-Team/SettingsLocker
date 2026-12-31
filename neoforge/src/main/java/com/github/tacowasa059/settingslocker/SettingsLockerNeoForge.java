package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import com.github.tacowasa059.settingslocker.server.LockCommands;
import com.github.tacowasa059.settingslocker.server.ServerSettings;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(SettingsLocker.MOD_ID)
public class SettingsLockerNeoForge {
    public SettingsLockerNeoForge(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent event) -> {
            PayloadRegistrar registrar = event.registrar("1");
            registrar.playToClient(SyncAllMessage.TYPE, SyncAllMessage.CODEC, (message, context) -> ClientSettings.receive(message));
            registrar.playToClient(SyncOneMessage.TYPE, SyncOneMessage.CODEC, (message, context) -> ClientSettings.receive(message));
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> LockCommands.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> ServerSettings.load(event.getServer()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerSettings.onPlayerJoin(player);
        });
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientSettings.onDisconnect());
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> ClientSettings.tick());
        }
    }
}
