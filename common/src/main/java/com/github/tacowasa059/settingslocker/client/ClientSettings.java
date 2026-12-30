package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import net.minecraft.client.Minecraft;

/** サーバーから受け取った設定。参加中だけ中身がある。メインスレッドから呼ぶ。 */
public final class ClientSettings {
    private static SettingsData data = new SettingsData();

    private ClientSettings() {
    }

    public static SettingsData data() {
        return data;
    }

    public static void receive(SyncAllMessage message) {
        data = new SettingsData(message.entries());
        apply();
    }

    public static void receive(SyncOneMessage message) {
        data.change(message.path(), message.category(), message.value());
        apply();
    }

    private static void apply() {
        KeyLocks.apply(data);
        DebugLocks.apply(data);
        OptionLocks.apply(data);
    }

    public static void onDisconnect() {
        data = new SettingsData();
        KeyLocks.restore();
        DebugLocks.restore();
        OptionLocks.restore();
    }

    public static void sendRestrictionMessage() {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(RestrictionMessage.create());
        }
    }
}
