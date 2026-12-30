package com.github.tacowasa059.settingslocker.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

final class RestrictionMessage {
    static Component create() {
        return Component.literal(ChatFormatting.RED + "[settingslocker]")
                .append(Component.translatable("settingslocker.restricted.message"));
    }
}
