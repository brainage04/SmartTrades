package io.github.brainage04.smarttrades;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.brainage04.smarttrades.config.EnumSmartTradesSetting;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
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

    private static boolean canConfigure(final CommandSourceStack source) {
        if (Commands.LEVEL_ADMINS.check(source.permissions())) {
            return true;
        }
        final ServerPlayer player = source.getPlayer();
        // /execute as changes the entity, not the sender (CommandSourceStack.java:149-176).
        return player != null
                && !source.isSilent()
                && source.getServer().isSingleplayerOwner(player.nameAndId())
                && source.withSource(player.commandSource()) == source;
    }

    private static int showAll(final CommandSourceStack source) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            SmartTrades.FEEDBACK.neutral(
                    source, "%s: %s", setting.key(), state(setting.get(config)));
        }
        return EnumSmartTradesSetting.values().length;
    }

    private static int showOne(
            final CommandSourceStack source, final EnumSmartTradesSetting setting) {
        return SmartTrades.FEEDBACK.neutral(
                source,
                "%s: %s",
                setting.key(),
                state(setting.get(SmartTradesConfigManager.config())));
    }

    private static int change(
            final CommandSourceStack source,
            final EnumSmartTradesSetting setting,
            final boolean enabled) {
        setting.set(SmartTradesConfigManager.config(), enabled);
        if (!SmartTradesConfigManager.save()) {
            return SmartTrades.FEEDBACK.failure(
                    source,
                    "%s is %s for this session, but %s could not be saved.",
                    setting.key(),
                    state(enabled),
                    SmartTradesConfigManager.FILE_NAME);
        }
        return SmartTrades.FEEDBACK.success(
                source, "%s is now %s.", true, setting.key(), state(enabled));
    }

    private static int reload(final CommandSourceStack source) {
        boolean failed = false;
        if (SmartTradesConfigManager.reload()) {
            SmartTrades.FEEDBACK.success(
                    source, "Reloaded %s.", false, SmartTradesConfigManager.FILE_NAME);
        } else {
            failed = true;
            SmartTrades.FEEDBACK.failure(
                    source,
                    "Could not reload %s. The current settings were kept.",
                    SmartTradesConfigManager.FILE_NAME);
        }
        switch (PlayerTradeFilters.shared().reload()) {
            case RELOADED ->
                    SmartTrades.FEEDBACK.success(
                            source, "Reloaded %s.", false, PlayerTradeFilters.FILE_NAME);
            case RECREATED ->
                    SmartTrades.FEEDBACK.success(
                            source,
                            "%s was missing and has been recreated without filters.",
                            false,
                            PlayerTradeFilters.FILE_NAME);
            case FAILED -> {
                failed = true;
                SmartTrades.FEEDBACK.failure(
                        source,
                        "Could not reload %s. The current filters were kept and will not be saved until a reload succeeds.",
                        PlayerTradeFilters.FILE_NAME);
            }
        }
        return failed ? 0 : showAll(source);
    }

    private static String state(final boolean enabled) {
        return enabled ? "enabled" : "disabled";
    }
}
