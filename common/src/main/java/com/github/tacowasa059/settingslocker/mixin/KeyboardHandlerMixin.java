package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.config.DebugKeys;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 制限中の操作だけを止める。他の処理はバニラ(と他の MOD)のまま。 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method = "handleDebugKeys", at = @At("HEAD"), cancellable = true)
    private void settingslocker$debugKey(int keyCode, CallbackInfoReturnable<Boolean> cir) {
        DebugKeys key = DebugKeys.byKeyCode(keyCode);
        if (key != null && key.isBlocked(ClientSettings.data())) {
            ClientSettings.sendRestrictionMessage();
            cir.setReturnValue(true);
        }
    }

    @Redirect(method = "keyPress", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;hideGui:Z"))
    private void settingslocker$toggleGui(Options options, boolean value) {
        if (settingslocker$allowed("key.debugF1", true)) options.hideGui = value;
    }

    @Redirect(method = "keyPress", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;renderDebug:Z"))
    private void settingslocker$toggleDebug(Options options, boolean value) {
        if (settingslocker$allowed("key.debugF3", true)) options.renderDebug = value;
    }

    @Redirect(method = "keyPress", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;renderDebugCharts:Z"))
    private void settingslocker$toggleCharts(Options options, boolean value) {
        if (settingslocker$allowed("key.debugF3", false)) options.renderDebugCharts = value;
    }

    @Redirect(method = "keyPress", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;renderFpsChart:Z"))
    private void settingslocker$toggleFps(Options options, boolean value) {
        if (settingslocker$allowed("key.debugF3", false)) options.renderFpsChart = value;
    }

    @Unique
    private static boolean settingslocker$allowed(String path, boolean notify) {
        if (!ClientSettings.data().isLocked(path)) return true;
        if (notify) ClientSettings.sendRestrictionMessage();
        return false;
    }
}
