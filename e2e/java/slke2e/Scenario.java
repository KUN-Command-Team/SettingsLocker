package slke2e;

import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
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
    private static final int F1 = com.mojang.blaze3d.platform.InputConstants.KEY_F1, F3 = com.mojang.blaze3d.platform.InputConstants.KEY_F3, J = com.mojang.blaze3d.platform.InputConstants.KEY_J, B = com.mojang.blaze3d.platform.InputConstants.KEY_B, G = com.mojang.blaze3d.platform.InputConstants.KEY_G, H = com.mojang.blaze3d.platform.InputConstants.KEY_H;

    private final Harness h;
    private final String address = setting("server");
    private final Path serverConfig = Path.of(setting("serverConfig"));
    private List<String> original;

    private Scenario(Harness h) {
        this.h = h;
    }

    /** JVM 引数 -Dslk.e2e.X か、環境変数 SLK_E2E_X から読む */
    private static String setting(String name) {
        return System.getProperty("slk.e2e." + name,
                System.getenv("SLK_E2E_" + name.replaceAll("([A-Z])", "_$1").toUpperCase(java.util.Locale.ROOT)));
    }

    /** 指定がなければ何もしない */
    public static void start() {
        String out = setting("out");
        if (out == null) return;
        Thread thread = new Thread(() -> {
            // NeoForge はゲーム本体ができる前に MOD を読み込む
            while (net.minecraft.client.Minecraft.getInstance() == null) Harness.sleep(100);
            Harness h = new Harness(Path.of(out));
            Scenario scenario = new Scenario(h);
            h.section("scenario", "without-mod".equals(setting("mode")) ? scenario::withoutMod : scenario::run);
            h.finish();
            h.run(h.mc::stop);
        }, "slk-e2e");
        thread.setDaemon(true);
        thread.start();
    }

    private void run() {
        if (!h.await(() -> h.mc.gui.overlay() == null && h.mc.gui.screen() != null, 180)) {
            throw new IllegalStateException("title screen not reached");
        }
        Harness.sleep(2000);
        h.run(() -> {
            h.mc.options.pauseOnLostFocus = false;
            // 前回の実行に左右されない初期状態
            h.mc.options.fov().set(70);
            h.mc.options.gamma().set(0.5);
            h.mc.options.graphicsPreset().set(net.minecraft.client.GraphicsPreset.FANCY);
            h.mc.options.invertMouseY().set(false);
            if (h.mc.gui.hud.isHidden() != false) h.mc.gui.hud.toggle();
            // 固定する視点と違う状態から始めて、退出後に戻ることを確かめる
            h.mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            h.mc.options.toggleSprint().set(false);
            h.mc.debugEntries.loadProfile(DebugScreenProfile.DEFAULT);
            h.mc.debugEntries.setOverlayVisible(false);
            h.mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.NEVER);
            h.mc.debugEntries.setStatus(DebugScreenEntries.CHUNK_BORDERS, DebugScreenEntryStatus.NEVER);
            h.mc.options.advancedItemTooltips = false;
            h.mc.options.fullscreen().set(false);
            h.mc.options.narrator().set(net.minecraft.client.NarratorStatus.SYSTEM);
            h.mc.options.save();
        });
        original = h.get(this::snapshot);
        connect();
        h.section("join", this::join);
        h.section("keys", this::keys);
        h.section("debug screen", this::debugScreenBypass);
        h.section("behaviour", this::behaviour);
        h.section("screens", this::screens);
        h.section("lists", this::lists);
        h.section("bypass", this::bypass);
        h.section("hotkeys", this::hotkeys);
        h.section("commands", this::commands);
        h.section("own changes", this::ownChanges);
        h.section("disconnect", this::disconnect);
        h.section("rejoin", this::rejoin);
        h.section("messages", this::messages);
        h.section("leave restore", this::leaveRestore);
        h.section("controls", this::controls);
        h.section("permission", this::permission); // 自分の権限を外すので最後
    }

    /** MOD を入れていないクライアントは参加できないこと */
    private void withoutMod() {
        if (!h.await(() -> h.mc.gui.overlay() == null && h.mc.gui.screen() != null, 180)) {
            throw new IllegalStateException("title screen not reached");
        }
        Harness.sleep(2000);
        h.run(() -> ConnectScreen.startConnecting(new TitleScreen(), h.mc, ServerAddress.parseString(address),
                new ServerData("e2e", address, ServerData.Type.OTHER), false, null));
        boolean rejected = h.await(() -> h.mc.player == null && h.mc.gui.screen() != null
                && (h.mc.gui.screen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen
                        // Forge のチャンネル不一致画面は別の型
                        || h.mc.gui.screen().getClass().getSimpleName().contains("Mismatch")), 90);
        Harness.sleep(5000);
        h.record("without mod: cannot join", rejected && h.get(() -> h.mc.player == null), h.get(this::screenText));
        screenshot("e2e-without-mod");
    }

    /**
     * 修飾キーはウィンドウの実際の入力状態を見るので、このウィンドウにだけメッセージを送る。
     * PC のキー入力は使わないので、他のウィンドウには影響しない。
     */
    private void holding(int virtualKey, int scanCode, java.util.function.BooleanSupplier seen, String name, Runnable body) {
        h.run(() -> {
            long window = org.lwjgl.sdl.SDLProperties.SDL_GetPointerProperty(
                    org.lwjgl.sdl.SDLVideo.SDL_GetWindowProperties(h.mc.getWindow().handle()), "SDL.window.win32.hwnd", 0);
            boolean alt = virtualKey == 0x12;
            long down = 1L | (long) scanCode << 16;
            org.lwjgl.system.windows.User32.SendMessage(null, window, alt ? 0x104 : 0x100, virtualKey, down);
            try {
                h.record("hotkeys: " + name + " is seen by the game", seen.getAsBoolean(), "");
                body.run();
            } finally {
                org.lwjgl.system.windows.User32.SendMessage(null, window, alt ? 0x105 : 0x101, virtualKey, down | 0xC0000000L);
            }
        });
        Harness.sleep(500);
    }

    private void tap(int key, int modifiers) {
        input(key, 1, modifiers);
        input(key, 0, modifiers);
    }

    /** 設定値ではなく、実際のウィンドウが全画面かどうか */
    private boolean windowFullscreen() {
        try {
            var method = h.mc.getWindow().getClass().getDeclaredMethod("isWindowFullscreen");
            method.setAccessible(true);
            return (boolean) method.invoke(h.mc.getWindow());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean charts() {
        var overlay = h.mc.getDebugOverlay();
        return overlay.showProfilerChart() || overlay.showFpsCharts() || overlay.showNetworkCharts();
    }

    private void shiftAndAltF3(String state, boolean shown) {
        holding(0x10, 0x2A, h.mc::hasShiftDown, "Shift", () -> tap(F3, 1));
        h.check("hotkeys: Shift+F3 does nothing while " + state,
                () -> h.mc.debugEntries.isOverlayVisible() == shown && !charts());
        holding(0x12, 0x38, h.mc::hasAltDown, "Alt", () -> tap(F3, com.mojang.blaze3d.platform.InputConstants.MOD_ALT));
        h.check("hotkeys: Alt+F3 does nothing while " + state,
                () -> h.mc.debugEntries.isOverlayVisible() == shown && !charts());
    }

    private void hotkeys() {
        shiftAndAltF3("F3 is forced off", false);
        command("locksettings @s value key.debugF3 true");
        shiftAndAltF3("F3 is forced on", true);
        command("locksettings @s value key.debugF3 false");

        h.check("hotkeys: narrator is available", () -> h.mc.getNarrator().isActive());
        var afterCtrlB = new java.util.concurrent.atomic.AtomicReference<net.minecraft.client.NarratorStatus>();
        int beforeCtrlB = refusals();
        holding(0x11, 0x1D, h.mc::hasControlDown, "Ctrl", () -> {
            tap(B, com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL);
            afterCtrlB.set(h.mc.options.narrator().get());
        });
        h.check("hotkeys: Ctrl+B is refused", () -> refusals() > beforeCtrlB);
        h.check("hotkeys: Ctrl+B leaves the narrator off",
                () -> afterCtrlB.get() == net.minecraft.client.NarratorStatus.OFF, () -> String.valueOf(afterCtrlB.get()));

        refused("hotkeys: F11", () -> press(com.mojang.blaze3d.platform.InputConstants.KEY_F11));
        Harness.sleep(1500);
        h.check("hotkeys: F11 stays windowed",
                () -> !windowFullscreen() && !h.mc.options.fullscreen().get());

        open(() -> new OptionsScreen(null, h.mc.options));
        h.run(() -> h.mc.getWindow().setWindowed(1000, 600));
        Harness.sleep(1500);
        value("hotkeys: resize keeps the forced option", "fov=90");
        value("hotkeys: resize keeps the forced key", "jump=key.keyboard.j");
        h.check("hotkeys: resize keeps the slider disabled", () -> !widget("options.fov").active);
        h.run(() -> h.mc.gui.setScreen(null));
        h.run(() -> h.mc.getWindow().setWindowed(854, 480));
        Harness.sleep(1000);

        // 解除すれば F11 が効く(上の確認が空振りでないことの裏付け)
        command("locksettings @s unlock options.fullscreen true");
        press(com.mojang.blaze3d.platform.InputConstants.KEY_F11);
        h.check("hotkeys: F11 works once unlocked", () -> windowFullscreen());
        press(com.mojang.blaze3d.platform.InputConstants.KEY_F11);
        h.check("hotkeys: F11 returns to windowed", () -> !windowFullscreen());
    }

    private void unlock(String path) {
        command("locksettings @s unlock " + path + " true");
    }

    private void set(String path, boolean value) {
        command("locksettings @s value " + path + " " + value);
    }

    private void pressAndWait(int key) {
        press(key);
        Harness.sleep(400);
    }

    private boolean tooltips() {
        return h.mc.options.advancedItemTooltips;
    }

    /**
     * 「効かない」だけの確認は、入力が届いていなくても合格する。固定を解除して、同じ操作が効くことを確かめる。
     * 値を指定した固定もここで確かめる。
     */
    private void controls() {
        command("locksettings @s active settingslocker.restrictedMessage true");
        command("locksettings @s unlock key.debugF3+H false");
        h.run(() -> h.mc.options.advancedItemTooltips = false);
        refused("controls: F3+H without a value", () -> debugKey(H));
        set("options.fullscreen", true);
        Harness.sleep(1500);
        h.check("controls: fullscreen value applied", () -> windowFullscreen());
        set("options.fullscreen", false);
        Harness.sleep(1500);
        command("locksettings @s value options.narrator chat");
        h.check("controls: narrator value applied",
                () -> h.mc.options.narrator().get() == net.minecraft.client.NarratorStatus.CHAT);
        command("locksettings @s value options.narrator off");
        command("locksettings @s unlock key.debugF3+H false");
        set("key.debugF3+H", false);
        debugKey(H);
        h.check("controls: locked F3+H stays off", () -> !tooltips());
        set("key.debugF3+H", true);
        h.check("controls: F3+H value is applied", this::tooltips);
        debugKey(H);
        h.check("controls: locked F3+H stays on", this::tooltips);
        unlock("key.debugF3+H");
        h.check("controls: F3+H state restored on unlock", () -> !tooltips());
        debugKey(H);
        h.check("controls: F3+H works once unlocked", this::tooltips);
        debugKey(H);

        set("key.debugF1", true);
        h.check("controls: F1 value is applied", () -> h.mc.gui.hud.isHidden());
        pressAndWait(F1);
        h.check("controls: locked F1 keeps the HUD hidden", () -> h.mc.gui.hud.isHidden());
        unlock("key.debugF1");
        h.check("controls: F1 state restored on unlock", () -> !h.mc.gui.hud.isHidden());
        pressAndWait(F1);
        h.check("controls: F1 works once unlocked", () -> h.mc.gui.hud.isHidden());
        pressAndWait(F1);

        unlock("key.debugF3");
        pressAndWait(F3);
        h.check("controls: F3 works once unlocked", () -> h.mc.debugEntries.isOverlayVisible());
        pressAndWait(F3);
        holding(0x10, 0x2A, h.mc::hasShiftDown, "Shift", () -> tap(F3, 1));
        h.check("controls: Shift+F3 opens the debug screen once unlocked", () -> h.mc.debugEntries.isOverlayVisible());
        pressAndWait(F3);
        holding(0x12, 0x38, h.mc::hasAltDown, "Alt", () -> tap(F3, com.mojang.blaze3d.platform.InputConstants.MOD_ALT));
        h.check("controls: Alt+F3 opens the debug screen once unlocked", () -> h.mc.debugEntries.isOverlayVisible());
        pressAndWait(F3);
        h.run(() -> h.mc.debugEntries.setStatus(DebugScreenEntries.PLAYER_POSITION, DebugScreenEntryStatus.ALWAYS_ON));
        h.check("controls: always-on entry shows once unlocked",
                () -> h.mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.PLAYER_POSITION));
        h.run(() -> h.mc.debugEntries.loadProfile(DebugScreenProfile.DEFAULT));
        for (int chart = 30; chart <= 32; chart++) {
            debugKey(chart);
            Harness.sleep(300);
            h.check("controls: F3+" + (chart - 29) + " works once unlocked", this::charts);
            debugKey(chart);
            h.run(() -> h.mc.debugEntries.setOverlayVisible(false));
        }

        set("key.debugF3+G", true);
        h.check("controls: F3+G value is applied", this::chunkBorders);
        debugKey(G);
        h.check("controls: locked F3+G stays on", this::chunkBorders);
        command("locksettings @s active key.debugF3+G true");
        boolean borders = h.get(this::chunkBorders);
        debugKey(G);
        h.check("controls: F3+G works once enabled", () -> chunkBorders() != borders);
        debugKey(G);

        String clipboard = h.get(() -> h.mc.keyboardHandler.getClipboard());
        // F3+I は見ている対象をコピーするので、足元を向く
        h.run(() -> h.mc.player.setXRot(90));
        Harness.sleep(500);
        for (var entry : new Object[][]{{"C", com.mojang.blaze3d.platform.InputConstants.KEY_C}, {"I", com.mojang.blaze3d.platform.InputConstants.KEY_I}}) {
            command("locksettings @s active key.debugF3+" + entry[0] + " true");
            h.run(() -> h.mc.keyboardHandler.setClipboard("untouched"));
            debugKey((int) entry[1]);
            Harness.sleep(300);
            h.check("controls: F3+" + entry[0] + " works once enabled",
                    () -> !h.mc.keyboardHandler.getClipboard().equals("untouched"));
        }
        h.run(() -> h.mc.keyboardHandler.setClipboard(clipboard));

        unlock("options.narrator");
        h.run(() -> h.mc.options.narrator().set(net.minecraft.client.NarratorStatus.OFF));
        holding(0x11, 0x1D, h.mc::hasControlDown, "Ctrl", () -> tap(B, com.mojang.blaze3d.platform.InputConstants.MOD_CONTROL));
        h.check("controls: Ctrl+B works once unlocked",
                () -> h.mc.options.narrator().get() != net.minecraft.client.NarratorStatus.OFF);
        h.run(() -> h.mc.options.narrator().set(net.minecraft.client.NarratorStatus.OFF));

        unlock("key.togglePerspective");
        CameraType camera = h.get(() -> h.mc.options.getCameraType());
        pressAndWait(com.mojang.blaze3d.platform.InputConstants.KEY_F5);
        h.check("controls: F5 works once unlocked", () -> h.mc.options.getCameraType() != camera);

        unlock("chat.editBox");
        open(() -> new ChatScreen("", false));
        h.run(() -> h.mc.gui.screen().charTyped(new CharacterEvent('a')));
        h.check("controls: chat box accepts typing once unlocked", () -> chatText().equals("a"), this::chatText);

        open(() -> new net.minecraft.client.gui.screens.options.controls.ControlsScreen(null, h.mc.options));
        h.check("controls: locked toggle options are disabled",
                () -> !nested("key.sneak").active && !nested("key.sprint").active);
        unlock("key.sneak.toggle");
        unlock("key.sprint.toggle");
        open(() -> new net.minecraft.client.gui.screens.options.controls.ControlsScreen(null, h.mc.options));
        h.check("controls: toggle options are enabled once unlocked",
                () -> nested("key.sneak").active && nested("key.sprint").active);

        unlock("key.jump");
        open(() -> new KeyBindsScreen(null, h.mc.options));
        h.check("controls: key entry is enabled once unlocked", () -> changeButton("key.jump").active);

        unlock("options.video");
        unlock("options.fov");
        open(() -> new OptionsScreen(null, h.mc.options));
        h.check("controls: button and slider are enabled once unlocked",
                () -> widget("options.video").active && widget("options.fov").active);
        int fov = h.get(() -> h.mc.options.fov().get());
        click(widget("options.fov"), 0.05);
        h.check("controls: dragging an unlocked slider changes the value", () -> h.mc.options.fov().get() != fov);
        click(widget("options.video"), 0.5);
        h.check("controls: clicking an unlocked button opens the screen",
                () -> !(h.mc.gui.screen() instanceof OptionsScreen));
        h.run(() -> h.mc.gui.setScreen(null));
        // 権限の確認が使う状態に戻す
        command("locksettings @s unlock options.fov false");
        command("locksettings @s value options.fov 60");
    }

    /** デバッグ表示を値つきで固定したまま退出し、固定前の状態に戻ることを確かめる */
    private void leaveRestore() {
        command("locksettings @s unlock key.debugF3+H false");
        for (String path : new String[]{"key.debugF1", "key.debugF3", "key.debugF3+G", "key.debugF3+H"}) {
            set(path, true);
        }
        set("key.debugF3+B", false);
        h.check("restore: debug views are forced on", () -> h.mc.gui.hud.isHidden()
                && h.mc.debugEntries.isOverlayVisible() && chunkBorders() && tooltips() && !hitboxes(), () -> debugState());
        h.run(() -> {
            h.mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("e2e"));
            h.mc.gui.setScreen(new TitleScreen());
        });
        Harness.sleep(3000);
        h.check("restore: debug views return after leaving", () -> !h.mc.gui.hud.isHidden()
                && !h.mc.debugEntries.isOverlayVisible() && !chunkBorders() && !tooltips() && hitboxes(), () -> debugState());
        connect();
    }

    private String debugState() {
        return "F1=" + h.mc.gui.hud.isHidden() + " F3=" + h.mc.debugEntries.isOverlayVisible()
                + " G=" + chunkBorders() + " H=" + tooltips();
    }

    private void permission() {
        value("permission: starts from the server value", "fov=60");
        command("deop " + h.get(() -> h.mc.getUser().getName()));
        int before = h.get(() -> count("command.unknown.command"));
        command("locksettings @s unlock options.fov true");
        command("locksettings @s value options.fov 100");
        command("locksettings config set value options.fov 33");
        command("locksettings config save");
        Harness.sleep(1500);
        h.check("permission: all four commands are refused", () -> count("command.unknown.command") >= before + 4,
                () -> String.valueOf(count("command.unknown.command") - before));
        h.check("permission: the forced value does not change", () -> snapshot().contains("fov=60"),
                () -> snapshot().toString());
        h.check("permission: the server config does not change", () -> !serverFile().contains("value: '33'"),
                this::serverFile);
    }

    private void connect() {
        h.run(() -> ConnectScreen.startConnecting(new TitleScreen(), h.mc, ServerAddress.parseString(address),
                new ServerData("e2e", address, ServerData.Type.OTHER), false, null));
        if (!h.await(() -> h.mc.player != null && h.mc.gui.screen() == null, 120)) {
            throw new IllegalStateException("could not join " + address + " screen=" + h.get(this::screenText));
        }
        Harness.sleep(3000);
    }

    private String screenText() {
        Screen screen = h.mc.gui.screen();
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
        list.add("chat=" + o.chatVisibility().get().name());
        list.add("gamma=" + o.gamma().get());
        list.add("clouds=" + o.cloudStatus().get());
        list.add("music=" + o.getSoundSourceOptionInstance(SoundSource.MUSIC).get());
        list.add("sneakToggle=" + o.toggleCrouch().get());
        list.add("mainHand=" + o.mainHand().get());
        list.add("attack=" + o.attackIndicator().get());
        list.add("graphics=" + o.cutoutLeaves().get() + "," + o.weatherRadius().get() + "," + o.vignette().get()
                + "," + o.improvedTransparency().get());
        list.add("preset=" + o.graphicsPreset().get().name());
        list.add("invertY=" + o.invertMouseY().get());
        list.add("distance=" + o.renderDistance().get());
        list.add("hitboxes=" + hitboxes());
        list.add("camera=" + o.getCameraType());
        list.add("sprintToggle=" + o.toggleSprint().get());
        return list;
    }

    private void value(String name, String expected) {
        h.check(name, () -> snapshot().contains(expected), () -> snapshot().toString());
    }

    private void join() {
        h.check("join: message shown", () -> count("settingslocker.playerjoin.message") > 0);
        h.check("join: narrator value applied",
                () -> h.mc.options.narrator().get() == net.minecraft.client.NarratorStatus.OFF);
        value("join: key locked to J", "jump=key.keyboard.j");
        value("join: perspective key unbound", "perspective=key.keyboard.unknown");
        h.check("join: camera forced to first person", () -> h.mc.options.getCameraType() == CameraType.FIRST_PERSON);
        value("join: integer option", "fov=90");
        value("join: double option above 1.0", "gamma=10.0");
        value("join: enum option", "clouds=OFF");
        value("join: chat shows commands only", "chat=SYSTEM");
        value("join: sound volume", "music=0.25");
        value("join: toggle option alias", "sneakToggle=true");
        value("join: arm option", "mainHand=LEFT");
        value("join: attack indicator", "attack=HOTBAR");
        value("join: graphics", "graphics=false,5,false,false");
        value("join: renamed option under its old name", "invertY=true");
        value("join: render distance", "distance=6");
        value("join: forced hitboxes", "hitboxes=true");
        value("join: sprint toggle alias", "sprintToggle=true");
    }

    private Method keyPressMethod;

    /** メインスレッドで呼ぶ */
    private void input(int key, int action, int modifiers) {
        try {
            if (keyPressMethod == null) {
                for (Method method : h.mc.keyboardHandler.getClass().getDeclaredMethods()) {
                    if (java.util.Arrays.equals(method.getParameterTypes(),
                            new Class<?>[]{long.class, int.class, KeyEvent.class})) {
                        method.setAccessible(true);
                        keyPressMethod = method;
                    }
                }
            }
            keyPressMethod.invoke(h.mc.keyboardHandler, h.mc.getWindow().handle(), action, new KeyEvent(key, key == B ? 'b' : 0, modifiers, false));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void press(int key) {
        h.run(() -> {
            input(key, 1, 0);
            input(key, 0, 0);
        });
    }

    /** F3 を押しながらの操作 */
    private void debugKey(int key) {
        h.run(() -> {
            input(F3, 1, 0);
            input(key, 1, 0);
            input(key, 0, 0);
            input(F3, 0, 0);
        });
    }

    private boolean hitboxes() {
        return h.mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES);
    }

    private int refusals() {
        return count("settingslocker.restricted.message");
    }

    /** 操作が MOD に拒否されたことを確かめる */
    private void refused(String name, Runnable input) {
        int before = refusals();
        input.run();
        h.check(name + " is refused", () -> refusals() > before);
    }

    private void keys() {
        refused("keys: F1", () -> press(F1));
        Harness.sleep(300);
        h.check("keys: F1 blocked", () -> !h.mc.gui.hud.isHidden());
        refused("keys: F3", () -> press(F3));
        Harness.sleep(300);
        h.check("keys: F3 blocked", () -> !h.mc.debugEntries.isOverlayVisible());
        // F3+1・2・3 のグラフは F3 画面も開くので、固定中は開かないこと
        for (int chart = 30; chart <= 32; chart++) {
            int key = chart;
            refused("keys: F3+" + (key - 29), () -> debugKey(key));
            Harness.sleep(300);
            h.check("keys: F3+" + (chart - 29) + " blocked", () -> !h.mc.debugEntries.isOverlayVisible() && !charts());
        }
        refused("keys: F3+B", () -> debugKey(B));
        h.check("keys: F3+B blocked", () -> hitboxes());
        boolean chunkBefore = h.get(() -> chunkBorders());
        refused("keys: F3+G", () -> debugKey(G));
        h.check("keys: F3+G blocked", () -> chunkBorders() == chunkBefore);
        debugKey(H);
        h.check("keys: unlocked F3+H still works", () -> h.mc.options.advancedItemTooltips);
        debugKey(H);
        h.check("keys: restriction message shown", () -> refusals() > 0);
    }

    private boolean chunkBorders() {
        return h.mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_BORDERS);
    }

    /** 1.21.9 以降の抜け道: 設定画面・プロファイル・キーの割り当て変更 */
    private void debugScreenBypass() {
        h.run(() -> h.mc.debugEntries.setStatus(DebugScreenEntries.PLAYER_POSITION, DebugScreenEntryStatus.ALWAYS_ON));
        h.check("debug screen: always-on position stays hidden",
                () -> !h.mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.PLAYER_POSITION));
        h.run(() -> {
            h.mc.debugEntries.loadProfile(DebugScreenProfile.PERFORMANCE);
            h.mc.debugEntries.setStatus(DebugScreenEntries.ENTITY_HITBOXES, DebugScreenEntryStatus.NEVER);
        });
        h.check("debug screen: a profile change cannot show text", () -> h.mc.debugEntries.getCurrentlyEnabled().stream()
                        .allMatch(id -> id.equals(DebugScreenEntries.ENTITY_HITBOXES) || id.equals(DebugScreenEntries.CHUNK_BORDERS)),
                () -> String.valueOf(h.mc.debugEntries.getCurrentlyEnabled()));
        h.check("debug screen: forced hitboxes stay on", this::hitboxes);
        h.run(() -> h.mc.debugEntries.loadProfile(DebugScreenProfile.DEFAULT));

        var key = h.mc.options.keyDebugShowChunkBorders;
        h.run(() -> {
            key.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.m"));
            net.minecraft.client.KeyMapping.resetMapping();
        });
        boolean before = h.get(this::chunkBorders);
        debugKey(com.mojang.blaze3d.platform.InputConstants.KEY_M);
        h.check("debug screen: a rebound debug key is still blocked", () -> chunkBorders() == before);
        h.run(() -> {
            key.setKey(key.getDefaultKey());
            net.minecraft.client.KeyMapping.resetMapping();
        });
    }

    private static Field fieldOfType(Class<?> owner, Class<?> type) {
        Field field = java.util.Arrays.stream(owner.getDeclaredFields())
                .filter(f -> f.getType() == type && !java.lang.reflect.Modifier.isStatic(f.getModifiers()))
                .findFirst().orElseThrow();
        field.setAccessible(true);
        return field;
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
        if (contents.getKey().matches("options\\.(generic|percent)_value") && contents.getArgs()[0] instanceof net.minecraft.network.chat.Component name
                && name.getContents() instanceof TranslatableContents inner) {
            return inner.getKey();
        }
        return contents.getKey();
    }

    private AbstractWidget widget(String key) {
        for (GuiEventListener child : h.mc.gui.screen().children()) {
            if (child instanceof AbstractWidget widget && keyOf(widget).equals(key)) return widget;
        }
        throw new IllegalStateException("no widget " + key);
    }

    private void open(java.util.function.Supplier<Screen> screen) {
        h.run(() -> h.mc.gui.setScreen(screen.get()));
        Harness.sleep(1000);
    }

    private void screenshot(String name) {
        Harness.sleep(500);
        h.run(() -> Screenshot.grab(h.mc.gameDirectory, name + ".png", h.mc.gameRenderer.mainRenderTarget(), 1, message -> {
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
            h.mc.gui.screen().mouseClicked(mouse(button.getX() + 2, button.getY() + 2, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT), false);
        });
        h.check("screens: right click copies the path", () -> h.mc.keyboardHandler.getClipboard().equals("options.sounds"),
                () -> h.mc.keyboardHandler.getClipboard());
        h.run(() -> h.mc.keyboardHandler.setClipboard("untouched"));
        click(widget("options.sounds"), 0.01);
        h.check("screens: left click does not copy the path",
                () -> h.mc.keyboardHandler.getClipboard().equals("untouched"), () -> h.mc.keyboardHandler.getClipboard());
        h.run(() -> h.mc.keyboardHandler.setClipboard(clipboard));

        open(() -> new KeyBindsScreen(null, h.mc.options));
        screenshot("e2e-keybinds");
        h.check("screens: locked key entry disabled", () -> !changeButton("key.jump").active);
        h.check("screens: other key entry enabled", () -> changeButton("key.sneak").active);

        open(() -> new ChatScreen("", false));
        h.run(() -> h.mc.gui.screen().charTyped(new CharacterEvent('a')));
        screenshot("e2e-chat");
        h.check("screens: locked chat box rejects typing", () -> chatText().isEmpty(), this::chatText);
        h.run(() -> h.mc.gui.setScreen(null));
    }

    private void key(int key, int action) {
        h.run(() -> input(key, action, 0));
    }

    private boolean holds(int key) {
        key(key, 1);
        boolean down = h.get(() -> h.mc.options.keyJump.isDown());
        key(key, 0);
        return down;
    }

    /** 状態の値ではなく、操作した結果を確かめる */
    private void behaviour() {
        h.record("behaviour: the forced key jumps", holds(J), "");
        h.record("behaviour: the original key does nothing", !holds(32), "");
        press(com.mojang.blaze3d.platform.InputConstants.KEY_F5);
        Harness.sleep(500);
        h.check("behaviour: F5 does not change the view", () -> h.mc.options.getCameraType() == CameraType.FIRST_PERSON);
        String clipboard = h.get(() -> h.mc.keyboardHandler.getClipboard());
        h.run(() -> h.mc.keyboardHandler.setClipboard("untouched"));
        h.run(() -> h.mc.player.setXRot(90));
        Harness.sleep(500);
        for (int key : new int[]{com.mojang.blaze3d.platform.InputConstants.KEY_C, com.mojang.blaze3d.platform.InputConstants.KEY_I}) {
            String name = "behaviour: F3+" + (key == com.mojang.blaze3d.platform.InputConstants.KEY_C ? "C" : "I");
            refused(name, () -> debugKey(key));
            h.check(name + " copies nothing", () -> h.mc.keyboardHandler.getClipboard().equals("untouched"),
                    () -> h.mc.keyboardHandler.getClipboard());
        }
        h.run(() -> h.mc.keyboardHandler.setClipboard(clipboard));

        open(() -> new OptionsScreen(null, h.mc.options));
        click(widget("options.video"), 0.5);
        h.check("behaviour: clicking a locked button opens nothing", () -> h.mc.gui.screen() instanceof OptionsScreen);
        click(widget("options.fov"), 0.05);
        value("behaviour: dragging a locked slider changes nothing", "fov=90");
    }

    private void click(AbstractWidget widget, double position) {
        h.run(() -> {
            double x = widget.getX() + widget.getWidth() * position;
            double y = widget.getY() + widget.getHeight() / 2.0;
            h.mc.gui.screen().mouseClicked(mouse(x, y, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT), false);
            h.mc.gui.screen().mouseDragged(mouse(x + 3, y, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT), 3, 0);
            h.mc.gui.screen().mouseReleased(mouse(x + 3, y, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT));
        });
        Harness.sleep(300);
    }

    private static MouseButtonEvent mouse(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
    }

    /** 一覧の中にあるウィジェットも探す */
    private static AbstractWidget deep(GuiEventListener parent, String key) {
        if (parent instanceof net.minecraft.client.gui.components.events.ContainerEventHandler container) {
            for (GuiEventListener child : container.children()) {
                if (child instanceof AbstractWidget widget && keyOf(widget).equals(key)) return widget;
                AbstractWidget found = deep(child, key);
                if (found != null) return found;
            }
        }
        return null;
    }

    private AbstractWidget nested(String key) {
        AbstractWidget widget = deep(h.mc.gui.screen(), key);
        if (widget == null) throw new IllegalStateException("no widget " + key);
        return widget;
    }

    private void lists() {
        open(() -> new OptionsScreen(null, h.mc.options));
        open(() -> new net.minecraft.client.gui.screens.options.VideoSettingsScreen(h.mc.gui.screen(), h.mc, h.mc.options));
        screenshot("e2e-video");
        h.check("lists: locked option in video settings disabled", () -> !nested("options.cutoutLeaves").active);
        h.check("lists: graphics preset disabled", () -> !nested("options.graphics.preset").active);
        h.check("lists: other option in video settings enabled", () -> nested("options.ao").active);
        open(() -> new OptionsScreen(null, h.mc.options));
        open(() -> new net.minecraft.client.gui.screens.options.SoundOptionsScreen(h.mc.gui.screen(), h.mc.options));
        screenshot("e2e-sound");
        h.check("lists: locked volume slider disabled", () -> !nested("soundCategory.music").active);
    }

    private void bypass() {
        h.run(() -> {
            h.mc.options.keyDrop.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
            net.minecraft.client.KeyMapping.resetMapping();
        });
        open(() -> new KeyBindsScreen(null, h.mc.options));
        h.run(() -> ((net.minecraft.client.gui.components.Button) nested("controls.resetAll")).onPress(new KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0, false)));
        h.check("bypass: reset all really ran", () -> h.mc.options.keyDrop.saveString().equals("key.keyboard.q"),
                () -> h.mc.options.keyDrop.saveString());
        value("bypass: reset all keys keeps the forced key", "jump=key.keyboard.j");
        h.run(() -> h.mc.gui.setScreen(null));
        h.run(() -> {
            h.mc.options.fov().set(50);
            h.mc.options.keyJump.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.space"));
            net.minecraft.client.KeyMapping.resetMapping();
            if (h.mc.gui.hud.isHidden() != true) h.mc.gui.hud.toggle();
        });
        value("bypass: an option changed by other code is put back", "fov=90");
        value("bypass: a key changed by other code is put back", "jump=key.keyboard.j");
        h.run(() -> {
            if (h.mc.gui.hud.isHidden()) h.mc.gui.hud.toggle();
        });
        h.run(() -> h.mc.reloadResourcePacks());
        Harness.sleep(8000);
        value("bypass: still forced after reloading resources", "fov=90");
    }

    private int count(String translationKey) {
        String text = net.minecraft.network.chat.Component.translatable(translationKey).getString();
        return log().split(java.util.regex.Pattern.quote(text), -1).length - 1;
    }

    private void messages() {
        command("locksettings config set active settingslocker.restrictedMessage false");
        int before = count("settingslocker.restricted.message");
        press(F1);
        Harness.sleep(1000);
        h.check("messages: restriction message can be turned off", () -> count("settingslocker.restricted.message") == before);
        h.check("messages: still restricted without the message", () -> !h.mc.gui.hud.isHidden());

        command("locksettings config set active settingslocker.joinMessage false");
        int joins = h.get(() -> count("settingslocker.playerjoin.message"));
        h.run(() -> {
            h.mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("e2e"));
            h.mc.gui.setScreen(new TitleScreen());
        });
        Harness.sleep(2000);
        connect();
        h.check("messages: join message can be turned off", () -> count("settingslocker.playerjoin.message") == joins);
    }

    private String chatText() {
        for (GuiEventListener child : h.mc.gui.screen().children()) {
            if (child instanceof EditBox box) return box.getValue();
        }
        throw new IllegalStateException("no chat box");
    }

    private AbstractWidget changeButton(String name) {
        try {
            for (GuiEventListener child : h.mc.gui.screen().children()) {
                if (!(child instanceof KeyBindsList list)) continue;
                for (Object entry : list.children()) {
                    if (!(entry instanceof KeyBindsList.KeyEntry)) continue;
                    Field nameField = fieldOfType(entry.getClass(), net.minecraft.network.chat.Component.class);
                    var component = (net.minecraft.network.chat.Component) nameField.get(entry);
                    if (component.getContents() instanceof TranslatableContents contents && contents.getKey().equals(name)) {
                        // 宣言順の最初のボタンが changeButton
                        Field button = fieldOfType(entry.getClass(), net.minecraft.client.gui.components.Button.class);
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
        h.run(() -> {
            // チャット非表示だとコマンドも送れないので、同じ処理内で一時的に表示にして送る
            var chat = h.mc.options.chatVisibility();
            if (chat.get() == net.minecraft.world.entity.player.ChatVisiblity.HIDDEN) {
                chat.set(net.minecraft.world.entity.player.ChatVisiblity.FULL);
                h.mc.options.broadcastOptions();
            }
            h.mc.player.connection.sendCommand(command);
        });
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
        command("locksettings @s value options.chat.visibility hidden");
        value("commands: chat can be turned off", "chat=HIDDEN");
        command("locksettings @s value options.chat.visibility full");
        value("commands: chat can be turned on", "chat=FULL");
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
            h.mc.disconnectFromWorld(net.minecraft.network.chat.Component.literal("e2e"));
            h.mc.gui.setScreen(new TitleScreen());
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
