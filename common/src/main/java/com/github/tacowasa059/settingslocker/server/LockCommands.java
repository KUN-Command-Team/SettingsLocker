package com.github.tacowasa059.settingslocker.server;

import com.github.tacowasa059.settingslocker.config.KeyNames;
import com.github.tacowasa059.settingslocker.network.SyncAllMessage;
import com.github.tacowasa059.settingslocker.network.SyncOneMessage;
import com.github.tacowasa059.settingslocker.platform.Services;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class LockCommands {
    private static final List<String> CATEGORIES = List.of("unlock", "key", "value", "active");

    private static final SuggestionProvider<CommandSourceStack> CATEGORY = (context, builder) ->
            SharedSuggestionProvider.suggest(CATEGORIES, builder);

    private static final SuggestionProvider<CommandSourceStack> PATH = (context, builder) ->
            SharedSuggestionProvider.suggest(ServerSettings.data().pathsWith(StringArgumentType.getString(context, "category")), builder);

    private static final SuggestionProvider<CommandSourceStack> VALUE = (context, builder) -> {
        String category = StringArgumentType.getString(context, "category");
        if (category.equals("unlock") || category.equals("active")) {
            return SharedSuggestionProvider.suggest(List.of("true", "false"), builder);
        }
        if (category.equals("key")) {
            return SharedSuggestionProvider.suggest(KeyNames.getShortNameSet(), builder);
        }
        return builder.buildFuture();
    };

    private LockCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("locksettings")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("targets", EntityArgument.players())
                        .then(Commands.argument("category", StringArgumentType.word()).suggests(CATEGORY)
                                .then(Commands.argument("path", StringArgumentType.word()).suggests(PATH)
                                        .then(Commands.argument("value", StringArgumentType.word()).suggests(VALUE)
                                                .executes(context -> change(context, EntityArgument.getPlayers(context, "targets"), false))))))
                .then(Commands.literal("config")
                        .then(Commands.literal("reload").executes(LockCommands::reload))
                        .then(Commands.literal("get")
                                .then(Commands.argument("key", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(ServerSettings.data().entries().keySet(), builder))
                                        .executes(LockCommands::get)))
                        .then(Commands.literal("set")
                                .then(Commands.argument("category", StringArgumentType.word()).suggests(CATEGORY)
                                        .then(Commands.argument("path", StringArgumentType.word()).suggests(PATH)
                                                .then(Commands.argument("value", StringArgumentType.word()).suggests(VALUE)
                                                        .executes(context -> change(context, context.getSource().getServer().getPlayerList().getPlayers(), true))))))
                        .then(Commands.literal("save").executes(LockCommands::save))));
    }

    private static int reload(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        if (!ServerSettings.load(source.getServer())) {
            source.sendFailure(Component.literal("[settingslocker] Failed to load the config. See the server log."));
            return 0;
        }
        SyncAllMessage message = new SyncAllMessage(ServerSettings.data().entries());
        source.getServer().getPlayerList().getPlayers().forEach(player -> Services.PLATFORM.send(player, message));
        source.sendSuccess(() -> prefixed(ChatFormatting.WHITE + "Configuration reloaded!"), true);
        return 1;
    }

    private static int get(CommandContext<CommandSourceStack> context) {
        String key = StringArgumentType.getString(context, "key");
        Map<String, String> map = ServerSettings.data().get(key);
        String text = key + " : " + (map == null ? Map.of() : map);
        context.getSource().sendSuccess(() -> prefixed(" " + ChatFormatting.AQUA + text), false);
        return 1;
    }

    private static int save(CommandContext<CommandSourceStack> context) {
        if (!ServerSettings.save()) {
            context.getSource().sendFailure(Component.literal("[settingslocker] Failed to save the config. See the server log."));
            return 0;
        }
        context.getSource().sendSuccess(() -> prefixed(ChatFormatting.WHITE + "Configuration saved!"), true);
        return 1;
    }

    private static int change(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets, boolean global) {
        String category = StringArgumentType.getString(context, "category");
        String path = StringArgumentType.getString(context, "path");
        String raw = StringArgumentType.getString(context, "value");
        String value = category.equalsIgnoreCase("key") && !KeyNames.hasKey(raw) ? "unknown" : raw;

        SyncOneMessage message = new SyncOneMessage(path, category, value);
        targets.forEach(player -> Services.PLATFORM.send(player, message));
        if (global) {
            ServerSettings.data().change(path, category, value);
        }
        context.getSource().sendSuccess(() -> prefixed(" Changed setting for Players " + targets.size() + ": "
                + ChatFormatting.AQUA + path + " " + category + ChatFormatting.GREEN + " -> " + ChatFormatting.AQUA + value), true);
        return targets.size();
    }

    private static Component prefixed(String text) {
        return Component.literal(ChatFormatting.GREEN + "[settingslocker]" + text);
    }
}
