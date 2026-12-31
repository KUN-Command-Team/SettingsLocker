package com.github.tacowasa059.settingslocker.mixin;

import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor {
    @Accessor("caption")
    Component settingslocker$getCaption();

    @Accessor("value")
    void settingslocker$setRawValue(Object value);
}
