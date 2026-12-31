package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 26.2 から F1 はここで処理される */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;toggle()V"))
    private void settingslocker$toggleHud(Hud hud) {
        if (ClientSettings.data().isLocked("key.debugF1")) {
            ClientSettings.sendRestrictionMessage();
        } else {
            hud.toggle();
        }
    }
}
