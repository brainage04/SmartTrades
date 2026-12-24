package io.github.brainage04.smarttrades;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.brainage04.brainagelib.feedback.AnswerRows;
import io.github.brainage04.brainagelib.help.HelpPage;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantment;

public final class SmartTradesCommands {
    private static final String ROOT_LITERAL = "smarttrades";
    private static final String REROLL_LITERAL = "reroll";
    private static final String FILTER_LITERAL = "filter";
    private static final String TOGGLE_LITERAL = "toggle";
    public static final List<String> REROLL_PATH = List.of(ROOT_LITERAL, REROLL_LITERAL);
    public static final List<String> FILTER_TOGGLE_PATH =
            List.of(ROOT_LITERAL, FILTER_LITERAL, TOGGLE_LITERAL);
    private static final String ITEM_ARGUMENT = "item";
    private static final String ENCHANTMENT_ARGUMENT = "enchantment";

    private static final HelpPage HELP =
            HelpPage.create(SmartTrades.FEEDBACK, ROOT_LITERAL)
                    .command("/smarttrades reroll", "reroll the open villager")
                    .command(
                            "/smarttrades filter <add|remove|toggle>",
                            "protect a trade",
                            "Then the item and, if you like, one enchantment")
                    .command("/smarttrades filter <list|clear>", "your protected trades")
                    .operatorCommand("/smarttrades config", "show and change the settings");

    private SmartTradesCommands() {}

    public static boolean isAvailable(
            final CommandDispatcher<?> dispatcher, final List<String> path) {
        return dispatcher.findNode(path) != null;
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        HELP.register(dispatcher);
        dispatcher.register(
                Commands.literal(ROOT_LITERAL)
                        .then(SmartTradesConfigCommand.node())
                        .then(
                                Commands.literal(REROLL_LITERAL)
                                        .executes(
                                                context -> reroll(context.getSource())))
                        .then(
                                Commands.literal(FILTER_LITERAL)
                                        .then(filterMutation("add", EnumMutation.ADD))
                                        .then(filterMutation("remove", EnumMutation.REMOVE))
                                        .then(filterMutation(TOGGLE_LITERAL, EnumMutation.TOGGLE))
                                        .then(
                                                Commands.literal("list")
                                                        .executes(
                                                                context ->
                                                                        list(context.getSource())))
                                        .then(
                                                Commands.literal("clear")
                                                        .executes(
                                                                context ->
                                                                        clear(
                                                                                context
                                                                                        .getSource())))));
    }

    /** The answers go to the player instead of the command's source, so they do not click. */
    private static int reroll(final CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        if (TradeRerollService.isCoolingDown(player)) {
            return 0;
        }
        if (!source.isSilent()) {
            SmartTrades.FEEDBACK.notificationSound(player);
        }
        return TradeRerollService.rerollTradingVillager(player);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> filterMutation(
            final String name, final EnumMutation mutation) {
        return Commands.literal(name)
                .then(
                        itemArgument()
                                .executes(
                                        context ->
                                                mutate(
                                                        context.getSource(),
                                                        IdentifierArgument.getId(
                                                                context, ITEM_ARGUMENT),
                                                        Optional.empty(),
                                                        mutation))
                                .then(
                                        enchantmentArgument()
                                                .executes(
                                                        context ->
                                                                mutate(
                                                                        context.getSource(),
                                                                        IdentifierArgument.getId(
                                                                                context,
                                                                                ITEM_ARGUMENT),
                                                                        Optional.of(
                                                                                IdentifierArgument
                                                                                        .getId(
                                                                                                context,
                                                                                                ENCHANTMENT_ARGUMENT)),
                                                                        mutation))));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Identifier> itemArgument() {
        return Commands.argument(ITEM_ARGUMENT, IdentifierArgument.id())
                .suggests(
                        (context, builder) ->
                                SharedSuggestionProvider.suggestResource(
                                        BuiltInRegistries.ITEM.keySet(), builder));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Identifier> enchantmentArgument() {
        return Commands.argument(ENCHANTMENT_ARGUMENT, IdentifierArgument.id())
                .suggests(
                        (context, builder) ->
                                SharedSuggestionProvider.suggestResource(
                                        context.getSource()
                                                .registryAccess()
                                                .lookupOrThrow(Registries.ENCHANTMENT)
                                                .listElementIds()
                                                .map(ResourceKey::identifier),
                                        builder));
    }

    private static int mutate(
            final CommandSourceStack source,
            final Identifier item,
            final Optional<Identifier> enchantment,
            final EnumMutation mutation)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        if (!BuiltInRegistries.ITEM.containsKey(item)) {
            return SmartTrades.FEEDBACK.failure(
                    source,
                    Component.translatableWithFallback(
                            "smarttrades.filter.unknown_item",
                            "Unknown item: %s",
                            item.toString()));
        }
        if (enchantment.isPresent()) {
            final ResourceKey<Enchantment> key =
                    ResourceKey.create(Registries.ENCHANTMENT, enchantment.get());
            if (source.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).isEmpty()) {
                return SmartTrades.FEEDBACK.failure(
                        source,
                        Component.translatableWithFallback(
                                "smarttrades.filter.unknown_enchantment",
                                "Unknown enchantment: %s",
                                enchantment.get().toString()));
            }
        }

        final TradeFilter filter = new TradeFilter(item, enchantment);
        final PlayerTradeFilters filters = PlayerTradeFilters.shared();
        if (mutation != EnumMutation.ADD) {
            final PlayerTradeFilters.Change removed = filters.remove(player, filter);
            if (mutation == EnumMutation.REMOVE || removed.changed()) {
                return changed(
                        source,
                        removed,
                        "removed",
                        "not_found",
                        "Removed protection for %s.",
                        "No protection existed for %s.",
                        filter);
            }
        }
        return changed(
                source,
                filters.add(player, filter),
                "added",
                "already_added",
                "Protected %s.",
                "Already protected %s.",
                filter);
    }

    private static int changed(
            final CommandSourceStack source,
            final PlayerTradeFilters.Change change,
            final String changedKey,
            final String unchangedKey,
            final String changedFallback,
            final String unchangedFallback,
            final TradeFilter filter) {
        return report(
                source,
                change,
                Component.translatableWithFallback(
                        "smarttrades.filter." + (change.changed() ? changedKey : unchangedKey),
                        change.changed() ? changedFallback : unchangedFallback,
                        filter.description(source.registryAccess())));
    }

    private static int report(
            final CommandSourceStack source,
            final PlayerTradeFilters.Change change,
            final Component message) {
        if (!change.changed()) {
            SmartTrades.FEEDBACK.neutral(source, message);
            return 0;
        }
        if (change.saved()) {
            return SmartTrades.FEEDBACK.success(source, message, false);
        }
        return SmartTrades.FEEDBACK.failure(
                source,
                Component.translatableWithFallback(
                        "smarttrades.filter.unsaved",
                        "%s This lasts for this session only, because %s could not be saved.",
                        message,
                        PlayerTradeFilters.FILE_NAME));
    }

    private static int list(final CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final List<TradeFilter> filters = PlayerTradeFilters.shared().get(player);
        final List<Identifier> defaults = PlayerTradeFilters.shared().defaults(player);
        final AnswerRows rows = AnswerRows.create();
        if (!defaults.isEmpty()) {
            rows.row(
                    AnswerRows.Cell.of(
                            Component.translatableWithFallback(
                                    "smarttrades.filter.defaults",
                                    "Protected on books at their highest level"),
                            TradeFilter.enchantmentNames(source.registryAccess(), defaults)));
        }
        if (!filters.isEmpty()) {
            rows.heading(
                    Component.translatableWithFallback(
                            "smarttrades.filter.list",
                            "Protected villager trades (%s):",
                            filters.size()));
        } else if (defaults.isEmpty()) {
            rows.text(
                    Component.translatableWithFallback(
                            "smarttrades.filter.empty", "You have no protected villager trades."));
        }
        for (final TradeFilter filter : filters) {
            rows.entry(filter.description(source.registryAccess()));
        }
        SmartTrades.FEEDBACK.rows(source, rows);
        return filters.size() + defaults.size();
    }

    private static int clear(final CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final PlayerTradeFilters.Change change = PlayerTradeFilters.shared().clear(player);
        return report(
                source,
                change,
                Component.translatableWithFallback(
                        change.changed()
                                ? "smarttrades.filter.cleared"
                                : "smarttrades.filter.empty",
                        change.changed()
                                ? "Cleared all protected villager trades."
                                : "You have no protected villager trades."));
    }

    private enum EnumMutation {
        ADD,
        REMOVE,
        TOGGLE
    }
}
