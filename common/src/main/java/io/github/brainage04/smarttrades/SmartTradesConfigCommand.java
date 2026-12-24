package io.github.brainage04.smarttrades;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.brainage04.smarttrades.config.EnumSmartTradesSetting;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;

final class SmartTradesConfigCommand {
    private static final String STATUS = "status";

    private SmartTradesConfigCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        final LiteralArgumentBuilder<CommandSourceStack> config =
                literal("config")
                        .requires(SmartTradesConfigCommand::canConfigure)
                        .executes(context -> showAll(context.getSource()))
                        .then(literal(STATUS).executes(context -> showAll(context.getSource())))
                        .then(literal("reload").executes(context -> reload(context.getSource())));
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            config.then(settingNode(setting));
        }
        return config;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> settingNode(
            final EnumSmartTradesSetting setting) {
        return literal(setting.key())
                .executes(context -> showOne(context.getSource(), setting))
                .then(literal(STATUS).executes(context -> showOne(context.getSource(), setting)))
                .then(
                        literal("enable")
                                .executes(context -> change(context.getSource(), setting, true)))
                .then(
                        literal("disable")
                                .executes(context -> change(context.getSource(), setting, false)))
                .then(
                        literal("toggle")
                                .executes(
                                        context ->
                                                change(
                                                        context.getSource(),
                                                        setting,
                                                        !setting.get(
                                                                SmartTradesConfigManager
                                                                        .config()))));
    }

    /**
     * Operators and the owner of a single-player world. Not command blocks, signs and functions,
     * since one file applies to every world.
     */
    private static boolean canConfigure(final CommandSourceStack source) {
        // Functions run silent (FunctionCommand.java:107).
        if (source.isSilent()) {
            return false;
        }
        final ServerPlayer player = source.getPlayer();
        // A sign or /execute as names a player who did not send the command.
        if (player != null && source.withSource(player.commandSource()) == source) {
            return Commands.LEVEL_GAMEMASTERS.check(source.permissions())
                    || source.getServer().isSingleplayerOwner(player.nameAndId());
        }
        // The console and RCON. A command block has level 2.
        // A function is compiled without a server, at function-permission-level of
        // server.properties
        // (Commands.createCompilationContext).
        return source.getServer() != null && Commands.LEVEL_OWNERS.check(source.permissions());
    }

    private static int showAll(final CommandSourceStack source) {
        final List<Component> settings = settings(source);
        SmartTrades.answer(source, settings);
        return settings.size();
    }

    private static List<Component> settings(final CommandSourceStack source) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final List<Component> lines = new ArrayList<>();
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            lines.add(setting.displayName().append(": " + state(setting.get(config))));
        }
        lines.add(
                Component.translatableWithFallback(
                                "config.smarttrades.default_protected_enchantments",
                                "Default Protected Enchantments")
                        .append(": ")
                        .append(
                                ComponentUtils.formatList(
                                        config.defaultProtectedEnchantments(),
                                        id -> TradeFilter.nameAndId(source.registryAccess(), id))));
        return lines;
    }

    private static int showOne(
            final CommandSourceStack source, final EnumSmartTradesSetting setting) {
        return SmartTrades.FEEDBACK.neutral(
                source,
                setting.displayName()
                        .append(": " + state(setting.get(SmartTradesConfigManager.config()))));
    }

    private static int change(
            final CommandSourceStack source,
            final EnumSmartTradesSetting setting,
            final boolean enabled) {
        setting.set(SmartTradesConfigManager.config(), enabled);
        if (!SmartTradesConfigManager.save()) {
            return SmartTrades.FEEDBACK.failure(
                    source,
                    setting.displayName()
                            .append(
                                    " is %s for this session, but %s could not be saved."
                                            .formatted(
                                                    state(enabled),
                                                    SmartTradesConfigManager.FILE_NAME)));
        }
        return SmartTrades.FEEDBACK.success(
                source,
                setting.displayName().append(" is now %s.".formatted(state(enabled))),
                true);
    }

    private static int reload(final CommandSourceStack source) {
        final List<Component> lines = new ArrayList<>();
        final boolean settingsLoaded = SmartTradesConfigManager.reload();
        lines.add(
                settingsLoaded
                        ? reloaded(SmartTradesConfigManager.FILE_NAME)
                        : failed(
                                "Could not reload %s. The current settings were kept.",
                                SmartTradesConfigManager.FILE_NAME));
        final PlayerTradeFilters.EnumReload filters = PlayerTradeFilters.shared().reload();
        lines.add(
                switch (filters) {
                    case RELOADED -> reloaded(PlayerTradeFilters.FILE_NAME);
                    case RECREATED ->
                            Component.literal(
                                            PlayerTradeFilters.FILE_NAME
                                                    + " was missing and has been recreated without filters.")
                                    .withStyle(ChatFormatting.GREEN);
                    case FAILED ->
                            failed(
                                    "Could not reload %s. The current filters were kept and will not be saved until a reload succeeds.",
                                    PlayerTradeFilters.FILE_NAME);
                });
        if (!settingsLoaded || filters == PlayerTradeFilters.EnumReload.FAILED) {
            return SmartTrades.FEEDBACK.failure(source, SmartTrades.lines(lines));
        }
        final List<Component> settings = settings(source);
        lines.addAll(settings);
        SmartTrades.answer(source, lines);
        return settings.size();
    }

    private static Component reloaded(final String fileName) {
        return Component.literal("Reloaded " + fileName + ".").withStyle(ChatFormatting.GREEN);
    }

    private static Component failed(final String message, final String fileName) {
        return Component.literal(message.formatted(fileName)).withStyle(ChatFormatting.RED);
    }

    private static String state(final boolean enabled) {
        return enabled ? "enabled" : "disabled";
    }
}
