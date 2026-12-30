package slke2e;

import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.controls.KeyBindsList;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundSource;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** サーバー側の初期設定(tools/e2e_run.py)と対になる確認手順。MOD の内部には触らない。 */
public final class Scenario {
    private static final int F1 = 290, F3 = 292, J = 74, B = 66, G = 71, H = 72;

    private final Harness h;
    private final String address = System.getenv("SLK_E2E_SERVER");
    private final Path serverConfig = Path.of(System.getenv("SLK_E2E_SERVER_CONFIG"));
    private List<String> original;

    private Scenario(Harness h) {
        this.h = h;
    }

    /** 環境変数がなければ何もしない */
    public static void start() {
        String out = System.getenv("SLK_E2E_OUT");
        if (out == null) return;
        Thread thread = new Thread(() -> {
            Harness h = new Harness(Path.of(out));
            h.section("scenario", new Scenario(h)::run);
            h.finish();
            h.run(h.mc::stop);
        }, "slk-e2e");
        thread.setDaemon(true);
        thread.start();
    }

    private void run() {
        if (!h.await(() -> h.mc.getOverlay() == null && h.mc.screen != null, 180)) {
            throw new IllegalStateException("title screen not reached");
        }
        Harness.sleep(2000);
        h.run(() -> {
            h.mc.options.pauseOnLostFocus = false;
            // 前回の実行に左右されない初期状態
            h.mc.options.fov().set(70);
            h.mc.options.gamma().set(0.5);
            h.mc.options.renderDistance().set(8);
            h.mc.options.hideGui = false;
            h.mc.options.renderDebug = false;
            h.mc.options.advancedItemTooltips = false;
            h.mc.options.save();
        });
        original = h.get(this::snapshot);
        connect();
        h.section("join", this::join);
        h.section("keys", this::keys);
        h.section("screens", this::screens);
        h.section("commands", this::commands);
        h.section("own changes", this::ownChanges);
        h.section("disconnect", this::disconnect);
        h.section("rejoin", this::rejoin);
        h.run(() -> h.mc.player.connection.sendCommand("stop"));
        Harness.sleep(3000);
    }

    private void connect() {
        h.run(() -> ConnectScreen.startConnecting(new TitleScreen(), h.mc, ServerAddress.parseString(address),
                new ServerData("e2e", address, false), false));
        if (!h.await(() -> h.mc.player != null && h.mc.screen == null, 120)) {
            throw new IllegalStateException("could not join " + address + " screen=" + h.get(this::screenText));
        }
        Harness.sleep(3000);
    }

    private String screenText() {
        Screen screen = h.mc.screen;
        if (screen == null) return "none, player=" + h.mc.player;
        StringBuilder text = new StringBuilder(screen.getClass().getSimpleName() + " " + screen.getTitle().getString());
        for (Field field : screen.getClass().getDeclaredFields()) {
            try {
                field.setAccessible(true);
                if (field.get(screen) instanceof net.minecraft.network.chat.Component component) {
                    text.append(" / ").append(component.getString());
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return text.toString();
    }

    private List<String> snapshot() {
        var o = h.mc.options;
        List<String> list = new ArrayList<>();
        list.add("jump=" + o.keyJump.saveString());
        list.add("perspective=" + o.keyTogglePerspective.saveString());
        list.add("fov=" + o.fov().get());
        list.add("gamma=" + o.gamma().get());
        list.add("clouds=" + o.cloudStatus().get());
        list.add("music=" + o.getSoundSourceOptionInstance(SoundSource.MUSIC).get());
        list.add("sneakToggle=" + o.toggleCrouch().get());
        list.add("mainHand=" + o.mainHand().get());
        list.add("attack=" + o.attackIndicator().get());
        list.add("graphics=" + o.graphicsMode().get().name());
        list.add("distance=" + o.renderDistance().get());
        list.add("hitboxes=" + h.mc.getEntityRenderDispatcher().shouldRenderHitBoxes());
        return list;
    }

    private void value(String name, String expected) {
        h.check(name, () -> snapshot().contains(expected), () -> snapshot().toString());
    }

    private void join() {
        value("join: key locked to J", "jump=key.keyboard.j");
        value("join: perspective key unbound", "perspective=key.keyboard.unknown");
        h.check("join: camera forced to first person", () -> h.mc.options.getCameraType() == CameraType.FIRST_PERSON);
        value("join: integer option", "fov=90");
        value("join: double option above 1.0", "gamma=10.0");
        value("join: enum option", "clouds=OFF");
        value("join: sound volume", "music=0.25");
        value("join: toggle option alias", "sneakToggle=true");
        value("join: arm option", "mainHand=LEFT");
        value("join: attack indicator", "attack=HOTBAR");
        value("join: graphics", "graphics=FAST");
        value("join: render distance", "distance=6");
        value("join: forced hitboxes", "hitboxes=true");
    }

    private void press(int key) {
        h.run(() -> {
            long window = h.mc.getWindow().getWindow();
            h.mc.keyboardHandler.keyPress(window, key, 0, 1, 0);
            h.mc.keyboardHandler.keyPress(window, key, 0, 0, 0);
        });
    }

    /** F3 を押しながらの操作は実キーの状態を見るので、処理メソッドを直接呼ぶ */
    private void debugKey(int key) {
        h.run(() -> {
            try {
                Method method = h.mc.keyboardHandler.getClass().getDeclaredMethod("handleDebugKeys", int.class);
                method.setAccessible(true);
                method.invoke(h.mc.keyboardHandler, key);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void keys() {
        press(F1);
        Harness.sleep(300);
        h.check("keys: F1 blocked", () -> !h.mc.options.hideGui);
        press(F3);
        Harness.sleep(300);
        h.check("keys: F3 blocked", () -> !h.mc.options.renderDebug);
        debugKey(B);
        h.check("keys: F3+B blocked", () -> h.mc.getEntityRenderDispatcher().shouldRenderHitBoxes());
        boolean chunkBefore = h.get(() -> chunkBorders());
        debugKey(G);
        h.check("keys: F3+G blocked", () -> chunkBorders() == chunkBefore);
        debugKey(H);
        h.check("keys: unlocked F3+H still works", () -> h.mc.options.advancedItemTooltips);
        debugKey(H);
        h.check("keys: restriction message shown", () -> log().contains("[settingslocker]"));
    }

    private boolean chunkBorders() {
        try {
            Field field = h.mc.debugRenderer.getClass().getDeclaredField("renderChunkborder");
            field.setAccessible(true);
            return field.getBoolean(h.mc.debugRenderer);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private String log() {
        try {
            return new String(Files.readAllBytes(h.mc.gameDirectory.toPath().resolve("logs/latest.log")), StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String keyOf(AbstractWidget widget) {
        if (!(widget.getMessage().getContents() instanceof TranslatableContents contents)) return "";
        if (contents.getKey().equals("options.generic_value") && contents.getArgs()[0] instanceof net.minecraft.network.chat.Component name
                && name.getContents() instanceof TranslatableContents inner) {
            return inner.getKey();
        }
        return contents.getKey();
    }

    private AbstractWidget widget(String key) {
        for (GuiEventListener child : h.mc.screen.children()) {
            if (child instanceof AbstractWidget widget && keyOf(widget).equals(key)) return widget;
        }
        throw new IllegalStateException("no widget " + key);
    }

    private void open(java.util.function.Supplier<Screen> screen) {
        h.run(() -> h.mc.setScreen(screen.get()));
        Harness.sleep(1000);
    }

    private void screenshot(String name) {
        Harness.sleep(500);
        h.run(() -> Screenshot.grab(h.mc.gameDirectory, name + ".png", h.mc.getMainRenderTarget(), message -> {
        }));
        Harness.sleep(500);
    }

    private void screens() {
        open(() -> new OptionsScreen(null, h.mc.options));
        screenshot("e2e-options");
        h.check("screens: locked button disabled", () -> !widget("options.video").active);
        h.check("screens: locked slider disabled", () -> !widget("options.fov").active);
        h.check("screens: other button enabled", () -> widget("options.sounds").active);

        String clipboard = h.get(() -> h.mc.keyboardHandler.getClipboard());
        h.run(() -> {
            AbstractWidget button = widget("options.sounds");
            h.mc.screen.mouseClicked(button.getX() + 2, button.getY() + 2, 1);
        });
        h.check("screens: right click copies the path", () -> h.mc.keyboardHandler.getClipboard().equals("options.sounds"),
                () -> h.mc.keyboardHandler.getClipboard());
        h.run(() -> h.mc.keyboardHandler.setClipboard(clipboard));

        open(() -> new KeyBindsScreen(null, h.mc.options));
        screenshot("e2e-keybinds");
        h.check("screens: locked key entry disabled", () -> !changeButton("key.jump").active);
        h.check("screens: other key entry enabled", () -> changeButton("key.sneak").active);

        open(() -> new ChatScreen(""));
        h.run(() -> h.mc.screen.charTyped('a', 0));
        screenshot("e2e-chat");
        h.check("screens: locked chat box rejects typing", () -> chatText().isEmpty(), this::chatText);
        h.run(() -> h.mc.setScreen(null));
    }

    private String chatText() {
        for (GuiEventListener child : h.mc.screen.children()) {
            if (child instanceof EditBox box) return box.getValue();
        }
        throw new IllegalStateException("no chat box");
    }

    private AbstractWidget changeButton(String name) {
        try {
            for (GuiEventListener child : h.mc.screen.children()) {
                if (!(child instanceof KeyBindsList list)) continue;
                for (Object entry : list.children()) {
                    if (!(entry instanceof KeyBindsList.KeyEntry)) continue;
                    Field nameField = entry.getClass().getDeclaredField("name");
                    nameField.setAccessible(true);
                    var component = (net.minecraft.network.chat.Component) nameField.get(entry);
                    if (component.getContents() instanceof TranslatableContents contents && contents.getKey().equals(name)) {
                        Field button = entry.getClass().getDeclaredField("changeButton");
                        button.setAccessible(true);
                        return (AbstractWidget) button.get(entry);
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("no key entry " + name);
    }

    private void command(String command) {
        h.run(() -> h.mc.player.connection.sendCommand(command));
        Harness.sleep(700);
    }

    private String serverFile() {
        try {
            return new String(Files.readAllBytes(serverConfig), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void commands() {
        command("locksettings @s value options.fov 100");
        value("commands: change one player's value", "fov=100");
        command("locksettings @s key key.jump K");
        value("commands: change one player's key", "jump=key.keyboard.k");
        command("locksettings @s unlock key.debugF3+B true");
        value("commands: unlock restores the forced debug state", "hitboxes=false");
        debugKey(B);
        value("commands: unlocked debug key works again", "hitboxes=true");
        command("locksettings config get options.fov");
        h.check("commands: per-player change stays out of the server config", () -> log().contains("options.fov : {unlock=false, value=90}"));
        command("locksettings config set value options.fov 80");
        value("commands: config set applies to players", "fov=80");
        command("locksettings config save");
        h.check("commands: config save writes the file", () -> serverFile().contains("value: '80'"), this::serverFile);
        try {
            Files.writeString(serverConfig, serverFile().replace("value: '80'", "value: '60'"), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        command("locksettings config reload");
        value("commands: config reload applies the file", "fov=60");
    }

    private void ownChanges() {
        h.run(() -> {
            h.mc.options.sensitivity().set(0.8);
            h.mc.options.keyDrop.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
            net.minecraft.client.KeyMapping.resetMapping();
            h.mc.options.save();
        });
        command("locksettings @s unlock options.gamma true");
        value("release: unlocked option restored at once", "gamma=0.5");
        h.run(() -> h.mc.options.gamma().set(0.7));
        command("locksettings @s unlock key.togglePerspective true");
        value("release: unlocked key restored at once", "perspective=key.keyboard.f5");
    }

    private void disconnect() {
        h.run(() -> {
            h.mc.level.disconnect();
            h.mc.clearLevel();
            h.mc.setScreen(new TitleScreen());
        });
        Harness.sleep(3000);
        List<String> expected = new ArrayList<>(original);
        expected.replaceAll(line -> line.startsWith("gamma=") ? "gamma=0.7" : line.startsWith("hitboxes=") ? "hitboxes=true" : line);
        h.check("disconnect: forced values restored, own change after unlock kept", () -> snapshot().equals(expected),
                () -> "expected " + expected + " got " + snapshot());
        h.check("disconnect: own option change kept", () -> h.mc.options.sensitivity().get() == 0.8);
        h.check("disconnect: own key change kept", () -> h.mc.options.keyDrop.saveString().equals("key.keyboard.g"));
        h.check("disconnect: options.txt restored", () -> optionsFile().contains("key_key.jump:key.keyboard.space") && optionsFile().contains("fov:0.0"),
                this::optionsFile);
    }

    private String optionsFile() {
        try {
            return Files.readString(h.mc.gameDirectory.toPath().resolve("options.txt"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void rejoin() {
        connect();
        value("rejoin: server config applied again", "fov=60");
        value("rejoin: key locked again", "jump=key.keyboard.j");
        press(J);
    }
}
