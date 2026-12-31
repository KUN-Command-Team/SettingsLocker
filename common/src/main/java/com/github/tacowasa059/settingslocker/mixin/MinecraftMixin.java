package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 26.2 から F11 はここで処理される。固定中は、切り替えてから戻すのではなく最初から効かせない */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Shadow
    private void toggleFullscreen() {
    }

    @Redirect(method = "handleGlobalKeyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;toggleFullscreen()V"))
    private void settingslocker$toggleFullscreen(Minecraft minecraft) {
        if (ClientSettings.data().isLocked("options.fullscreen")) {
            ClientSettings.sendRestrictionMessage();
        } else {
            toggleFullscreen();
        }
    }
}
