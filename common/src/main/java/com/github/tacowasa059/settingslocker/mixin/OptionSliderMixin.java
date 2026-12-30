package com.github.tacowasa059.settingslocker.mixin;

import com.github.tacowasa059.settingslocker.client.WidgetKeyHolder;
import com.github.tacowasa059.settingslocker.client.WidgetKeys;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.OptionInstance$OptionInstanceSliderButton")
public abstract class OptionSliderMixin {
    @Shadow @Final private OptionInstance<?> instance;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void settingslocker$onInit(CallbackInfo ci) {
        var caption = ((OptionInstanceAccessor) (Object) instance).settingslocker$getCaption();
        if (caption.getContents() instanceof TranslatableContents contents) {
            String key = contents.getKey();
            ((WidgetKeyHolder) this).settingslocker$setKey(key);
            if (!key.startsWith("key.") && WidgetKeys.isLocked(key)) {
                ((AbstractWidget) (Object) this).active = false;
            }
        }
    }
}
