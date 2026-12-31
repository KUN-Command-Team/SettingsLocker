package com.github.tacowasa059.settingslocker.client;

import com.github.tacowasa059.settingslocker.config.GraphicsSplit;
import com.github.tacowasa059.settingslocker.config.OldNames;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundEvents;

/** ウィジェットの見出しから設定パスを決める。 */
public final class WidgetKeys {
    private WidgetKeys() {
    }

    /** 翻訳キーを持たない場合は空文字 */
    public static String of(Component message) {
        if (!(message.getContents() instanceof TranslatableContents contents)) return "";
        String key = contents.getKey();
        // 「項目: 値」形式は項目側のキーを使う
        if (key.equals("options.generic_value") && contents.getArgs().length > 0
                && contents.getArgs()[0] instanceof Component name
                && name.getContents() instanceof TranslatableContents inner) {
            key = inner.getKey();
        }
        if (key.startsWith("key.") && !key.endsWith(".toggle") && !isKeyBindScreen()) {
            key += ".toggle";
        }
        return key;
    }

    /** キー割り当て画面のボタンは KeyEntry 側で扱う */
    public static boolean isKeyBindScreen() {
        var screen = Minecraft.getInstance().gui.screen();
        return screen != null && screen.getTitle().getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("controls.keybinds.title");
    }

    public static boolean isLocked(String key) {
        if (key.isEmpty()) return false;
        var data = ClientSettings.data();
        return data.isLocked(key) || data.isLocked(OldNames.of(key)) || data.isLocked(GraphicsSplit.PATH) && GraphicsSplit.covers(key);
    }

    public static void copy(String key) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.0f, 0.25f));
        minecraft.keyboardHandler.setClipboard(key);
    }
}
