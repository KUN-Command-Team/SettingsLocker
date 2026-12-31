package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.WidgetKeyHolder;
import com.github.tacowasa059.settingslocker.client.WidgetKeys;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractWidget.class)
public abstract class AbstractWidgetMixin implements WidgetKeyHolder {
    @Unique
    private String settingslocker$key = "";

    @Shadow public boolean active;
    @Shadow public boolean visible;

    @Shadow public abstract boolean isMouseOver(double x, double y);

    @Inject(method = "<init>", at = @At("TAIL"))
    private void settingslocker$onInit(int x, int y, int width, int height, Component message, CallbackInfo ci) {
        settingslocker$apply(message);
    }

    /** 切り替え式のボタンは、空の表示で作られてからラベルが入る */
    @Inject(method = "setMessage", at = @At("TAIL"))
    private void settingslocker$onSetMessage(Component message, CallbackInfo ci) {
        if (settingslocker$key.isEmpty()) settingslocker$apply(message);
    }

    @Unique
    private void settingslocker$apply(Component message) {
        String key = WidgetKeys.of(message);
        settingslocker$key = key;
        if (!WidgetKeys.isKeyBindScreen() && WidgetKeys.isLocked(key)) {
            active = false;
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void settingslocker$copyPath(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && active && visible && !settingslocker$key.isEmpty() && isMouseOver(event.x(), event.y())) {
            WidgetKeys.copy(settingslocker$key);
            cir.setReturnValue(true);
        }
    }

    @Override
    public void settingslocker$setKey(String key) {
        settingslocker$key = key;
    }
}
