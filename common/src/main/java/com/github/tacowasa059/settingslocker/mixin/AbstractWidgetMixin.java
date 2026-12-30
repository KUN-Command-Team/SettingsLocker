package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.WidgetKeyHolder;
import com.github.tacowasa059.settingslocker.client.WidgetKeys;
import net.minecraft.client.gui.components.AbstractWidget;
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

    @Shadow protected abstract boolean clicked(double x, double y);

    @Inject(method = "<init>", at = @At("TAIL"))
    private void settingslocker$onInit(int x, int y, int width, int height, Component message, CallbackInfo ci) {
        String key = WidgetKeys.of(message);
        settingslocker$key = key;
        if (!WidgetKeys.isKeyBindScreen() && WidgetKeys.isLocked(key)) {
            active = false;
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void settingslocker$copyPath(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (button == 1 && active && visible && !settingslocker$key.isEmpty() && clicked(x, y)) {
            WidgetKeys.copy(settingslocker$key);
            cir.setReturnValue(true);
        }
    }

    @Override
    public void settingslocker$setKey(String key) {
        settingslocker$key = key;
    }
}
