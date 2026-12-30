package com.github.tacowasa059.settingslocker.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** 明るさを 1.0 より大きくできるようにする */
@Mixin(OptionInstance.UnitDouble.class)
public abstract class UnitDoubleMixin {
    @Inject(method = "validateValue(Ljava/lang/Double;)Ljava/util/Optional;", at = @At("HEAD"), cancellable = true)
    private void settingslocker$validate(Double value, CallbackInfoReturnable<Optional<Double>> cir) {
        cir.setReturnValue(value >= 0.0D && value <= 100D ? Optional.of(value) : Optional.empty());
    }
}
