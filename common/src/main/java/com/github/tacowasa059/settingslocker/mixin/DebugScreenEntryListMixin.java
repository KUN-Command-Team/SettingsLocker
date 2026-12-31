package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.client.DebugLocks;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(DebugScreenEntryList.class)
public abstract class DebugScreenEntryListMixin {
    @Shadow @Final private List<ResourceKey<DebugScreenEntry>> currentlyEnabled;
    @Shadow private boolean isOverlayVisible;

    @Inject(method = "rebuildCurrentList", at = @At("TAIL"))
    private void settingslocker$filter(CallbackInfo ci) {
        DebugLocks.filter(currentlyEnabled, isOverlayVisible);
    }

    @Inject(method = "toggleDebugOverlay", at = @At("HEAD"), cancellable = true)
    private void settingslocker$toggle(CallbackInfo ci) {
        if (ClientSettings.data().isLocked("key.debugF3")) {
            ClientSettings.sendRestrictionMessage();
            ci.cancel();
        }
    }
}
