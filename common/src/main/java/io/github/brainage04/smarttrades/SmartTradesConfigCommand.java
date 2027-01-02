package io.github.brainage04.smarttrades;

import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.command.ConfigCommand;
import io.github.brainage04.brainagelib.feedback.AnswerRows;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import io.github.brainage04.smarttrades.config.EnumSmartTradesSetting;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class SmartTradesConfigCommand {
    private static final String STATUS = "status";

    private SmartTradesConfigCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        final LiteralArgumentBuilder<CommandSourceStack> config =
                literal("config")
                        .requires(IServerPlatform.get().settingsPermission())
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

    private static int showAll(final CommandSourceStack source) throws CommandSyntaxException {
        requireAllowed(source);
        return showAll(source, SmartTrades.FEEDBACK);
    }

    private static int showAll(final CommandSourceStack source, final ModFeedback feedback) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final EnumSmartTradesSetting[] settings = EnumSmartTradesSetting.values();
        final AnswerRows rows = AnswerRows.create();
        for (final EnumSmartTradesSetting setting : settings) {
            rows.row(cell(setting));
        }
        final List<Identifier> kept =
                config.defaultProtectedEnchantments().stream().map(Identifier::parse).toList();
        rows.heading(
                        Component.translatableWithFallback(
                                        "config.smarttrades.default_protected_enchantments",
                                        "Default Keep List")
                                .append(":"))
                .names(TradeFilter.enchantmentNames(source.getServer().registryAccess(), kept));
        feedback.rows(source, rows);
        return settings.length + 1;
    }

    private static AnswerRows.Cell cell(final EnumSmartTradesSetting setting) {
        return AnswerRows.Cell.onOff(
                        setting.displayName(), setting.get(SmartTradesConfigManager.config()))
                .command("/smarttrades config " + setting.key() + " ");
    }

    private static int showOne(
            final CommandSourceStack source, final EnumSmartTradesSetting setting)
            throws CommandSyntaxException {
        requireAllowed(source);
        return SmartTrades.FEEDBACK.rows(source, AnswerRows.create().row(cell(setting)));
    }

    private static int change(
            final CommandSourceStack source,
            final EnumSmartTradesSetting setting,
            final boolean enabled)
            throws CommandSyntaxException {
        requireAllowed(source);
        setting.set(SmartTradesConfigManager.config(), enabled);
        if (!SmartTradesConfigManager.save()) {
            return SmartTrades.FEEDBACK.failure(
                    source,
                    setting.displayName()
                            .append(" is ")
                            .append(AnswerRows.onOff(enabled))
                            .append(
                                    " for this session, but %s could not be saved."
                                            .formatted(SmartTradesConfigManager.FILE_NAME)));
        }
        return SmartTrades.FEEDBACK.success(
                source, AnswerRows.nowOnOff(setting.displayName(), enabled), true);
    }

    private static int reload(final CommandSourceStack source) throws CommandSyntaxException {
        requireAllowed(source);
        final boolean settingsLoaded = SmartTradesConfigManager.reload();
        if (settingsLoaded) {
            SmartTrades.FEEDBACK.success(
                    source, "Reloaded %s.", false, SmartTradesConfigManager.FILE_NAME);
        } else {
            SmartTrades.FEEDBACK.failure(
                    source,
                    "Could not reload %s. The current settings were kept.",
                    SmartTradesConfigManager.FILE_NAME);
        }
        final ModFeedback nextLine = SmartTrades.FEEDBACK.withoutPrefix();
        final PlayerTradeFilters.EnumReload filters = PlayerTradeFilters.shared().reload();
        switch (filters) {
            case RELOADED ->
                    nextLine.success(source, "Reloaded %s.", false, PlayerTradeFilters.FILE_NAME);
            case RECREATED ->
                    nextLine.success(
                            source,
                            "%s was missing and has been recreated without filters.",
                            false,
                            PlayerTradeFilters.FILE_NAME);
            case FAILED ->
                    nextLine.failure(
                            source,
                            "Could not reload %s. The current filters were kept and will not be saved until a reload succeeds.",
                            PlayerTradeFilters.FILE_NAME);
        }
        if (!settingsLoaded || filters == PlayerTradeFilters.EnumReload.FAILED) {
            return 0;
        }
        return showAll(source, nextLine);
    }

    private static void requireAllowed(final CommandSourceStack source)
            throws CommandSyntaxException {
        if (!ConfigCommand.mayChangeSettings(source)) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create();
        }
    }
}
