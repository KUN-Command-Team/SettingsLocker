package com.github.tacowasa059.settingslocker;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.server.LockCommands;
import com.github.tacowasa059.settingslocker.server.ServerSettings;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(SettingsLocker.MOD_ID)
public class SettingsLockerForge {
    public SettingsLockerForge() {
        ForgeNetwork.register();
        RegisterCommandsEvent.BUS.addListener((RegisterCommandsEvent event) -> LockCommands.register(event.getDispatcher()));
        ServerStartingEvent.BUS.addListener((ServerStartingEvent event) -> ServerSettings.load(event.getServer()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerSettings.onPlayerJoin(player);
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientPlayerNetworkEvent.LoggingOut.BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientSettings.onDisconnect());
            TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) -> ClientSettings.tick());
        }
    }
}
