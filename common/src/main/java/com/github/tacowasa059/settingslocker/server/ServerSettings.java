package com.github.tacowasa059.settingslocker.server;

import com.github.tacowasa059.settingslocker.SettingsLocker;
import com.github.tacowasa059.settingslocker.config.SettingsData;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.platform.Services;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ServerSettings {
    private static final String FILE_NAME = "settingslocker.yml";
    private static final String HEADER = """
            ###############################
            # unlock: trueのとき、何も変更しない
            # unlock: falseのとき、keyを変更できなくする
            #     keyが指定されていれば、指定されたkeyに割り当てる
            #     keyが指定されていなければ、キー割り当てを変更しない
            #     keyは大文字・小文字を区別しない
            # modで追加されたキーを設定したい場合は、ボタンを右クリックする
            #  or
            # 対象modのlangファイルなどから対象となるパスを見つけてください。

            """;

    private static SettingsData data = new SettingsData();

    private ServerSettings() {
    }

    public static SettingsData data() {
        return data;
    }

    private static Path file() {
        return Services.PLATFORM.configDir().resolve(FILE_NAME);
    }

    /** 読み込みに失敗した場合は直前の内容を残して false */
    public static boolean load(MinecraftServer server) {
        Path file = file();
        try {
            if (!Files.exists(file)) {
                copyDefault(server, file);
            }
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                data = SettingsData.parse(reader, warning -> SettingsLocker.LOG.warn("{}: {}", file, warning));
            }
            SettingsLocker.LOG.info("Loaded {} entries from {}", data.entries().size(), file);
            return true;
        } catch (Exception e) {
            SettingsLocker.LOG.error("Failed to load {}. Fix the file and run /locksettings config reload", file, e);
            return false;
        }
    }

    public static boolean save() {
        Path file = file();
        try {
            Files.writeString(file, HEADER + data.toYaml(), StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            SettingsLocker.LOG.error("Failed to save {}", file, e);
            return false;
        }
    }

    private static void copyDefault(MinecraftServer server, Path file) throws IOException {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(SettingsLocker.MOD_ID, FILE_NAME);
        var resource = server.getResourceManager().getResource(id)
                .orElseThrow(() -> new IOException("default " + id + " not found"));
        Files.createDirectories(file.getParent());
        try (InputStream in = resource.open()) {
            Files.copy(in, file);
        }
    }

    public static void onPlayerJoin(ServerPlayer player) {
        Services.PLATFORM.send(player, new SyncAllMessage(data.entries()));
        if (!data.isDisabled(SettingsData.JOIN_MESSAGE)) {
            player.sendSystemMessage(Component.literal(ChatFormatting.GREEN + "[settingslocker]")
                    .append(Component.translatable("settingslocker.playerjoin.message")));
        }
    }
}
