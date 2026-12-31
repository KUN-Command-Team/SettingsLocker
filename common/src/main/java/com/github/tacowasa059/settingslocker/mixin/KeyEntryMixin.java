package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.WidgetKeys;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyBindsList.KeyEntry.class)
public class KeyEntryMixin {
    @Shadow @Final private Component name;
    @Shadow @Final private Button changeButton;
    @Shadow @Final private Button resetButton;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void settingslocker$onInit(CallbackInfo ci) {
        settingslocker$lock();
    }

    @Inject(method = "refreshEntry", at = @At("TAIL"))
    private void settingslocker$onRefresh(CallbackInfo ci) {
        settingslocker$lock();
    }

    @Unique
    private void settingslocker$lock() {
        if (name.getContents() instanceof TranslatableContents contents && WidgetKeys.isLocked(contents.getKey())) {
            changeButton.active = false;
            resetButton.active = false;
        }
    }
}
