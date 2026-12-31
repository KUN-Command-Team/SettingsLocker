package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 26.1 から F1 は割り当てを変えられるキーになり、ここで処理される */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Redirect(method = "handleKeybinds", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;hideGui:Z"))
    private void settingslocker$toggleGui(Options options, boolean value) {
        if (ClientSettings.data().isLocked("key.debugF1")) {
            ClientSettings.sendRestrictionMessage();
        } else {
            options.hideGui = value;
        }
    }
}
