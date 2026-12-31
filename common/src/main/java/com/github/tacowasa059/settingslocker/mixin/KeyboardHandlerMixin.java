package com.github.tacowasa059.settingslocker.mixin;

import net.minecraft.client.NarratorStatus;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.Window;
import com.github.tacowasa059.settingslocker.client.ClientSettings;
import com.github.tacowasa059.settingslocker.config.DebugKeys;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 制限中の操作だけを止める。他の処理はバニラ(と他の MOD)のまま。 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    /** デバッグ用のキーは割り当てを変えられるので、キー番号ではなく KeyMapping で判定する */
    @Inject(method = "handleDebugKeys", at = @At("HEAD"), cancellable = true)
    private void settingslocker$debugKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        Options options = Minecraft.getInstance().options;
        // グラフは F3 画面も開くので、F3 を固定しているときは止める
        if ((options.keyDebugPofilingChart.matches(event) || options.keyDebugFpsCharts.matches(event)
                || options.keyDebugNetworkCharts.matches(event)) && ClientSettings.data().isLocked("key.debugF3")) {
            ClientSettings.sendRestrictionMessage();
            cir.setReturnValue(true);
            return;
        }
        DebugKeys key = null;
        if (options.keyDebugShowHitboxes.matches(event)) key = DebugKeys.HITBOXES;
        else if (options.keyDebugCopyLocation.matches(event)) key = DebugKeys.COPY_LOCATION;
        else if (options.keyDebugShowChunkBorders.matches(event)) key = DebugKeys.CHUNK_BORDERS;
        else if (options.keyDebugShowAdvancedTooltips.matches(event)) key = DebugKeys.TOOLTIPS;
        else if (options.keyDebugCopyRecreateCommand.matches(event)) key = DebugKeys.COPY_DATA;
        if (key != null && key.isBlocked(ClientSettings.data())) {
            ClientSettings.sendRestrictionMessage();
            cir.setReturnValue(true);
        }
    }

    @Redirect(method = "keyPress", at = @At(value = "FIELD", opcode = 181 /* PUTFIELD */,
            target = "Lnet/minecraft/client/Options;hideGui:Z"))
    private void settingslocker$toggleGui(Options options, boolean value) {
        if (settingslocker$allowed("key.debugF1")) options.hideGui = value;
    }

    @Unique
    private static boolean settingslocker$allowed(String path) {
        if (!ClientSettings.data().isLocked(path)) return true;
        ClientSettings.sendRestrictionMessage();
        return false;
    }

    // 固定中のホットキーは、値を書き換えてから戻すのではなく、最初から効かせない(一瞬変わると紛らわしい)

    @Redirect(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/Window;toggleFullScreen()V"))
    private void settingslocker$toggleFullScreen(Window window) {
        if (ClientSettings.data().isLocked("options.fullscreen")) {
            ClientSettings.sendRestrictionMessage();
        } else {
            window.toggleFullScreen();
        }
    }

    /** Ctrl+B。固定中は今の状態を返して、変わらないようにする */
    @Redirect(method = "keyPress", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/NarratorStatus;byId(I)Lnet/minecraft/client/NarratorStatus;"))
    private NarratorStatus settingslocker$cycleNarrator(int id) {
        if (ClientSettings.data().isLocked("options.narrator")) {
            ClientSettings.sendRestrictionMessage();
            return Minecraft.getInstance().options.narrator().get();
        }
        return NarratorStatus.byId(id);
    }
}
