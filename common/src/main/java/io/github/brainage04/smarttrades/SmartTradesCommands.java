package io.github.brainage04.smarttrades;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.brainage04.brainagelib.feedback.ModFeedback;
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

    private static final ModFeedback FEEDBACK = ModFeedback.create(SmartTrades.MOD_NAME);
    private static final HelpPage HELP =
            HelpPage.create(FEEDBACK, ROOT_LITERAL)
                    .line("/smarttrades reroll – reroll the villager you are trading with")
                    .line(
                            "/smarttrades filter <add|remove|toggle> <item> [enchantment] – protect trades")
                    .line("/smarttrades filter <list|clear> – show or clear your protected trades")
                    .line("/smarttrades config – operator-only settings");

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
                                                context ->
                                                        TradeRerollService.rerollTradingVillager(
                                                                context.getSource()
                                                                        .getPlayerOrException())))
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
            source.sendFailure(
                    Component.translatableWithFallback(
                            "smarttrades.filter.unknown_item",
                            "Unknown item: %s",
                            item.toString()));
            return 0;
        }
        if (enchantment.isPresent()) {
            final ResourceKey<Enchantment> key =
                    ResourceKey.create(Registries.ENCHANTMENT, enchantment.get());
            if (source.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).isEmpty()) {
                source.sendFailure(
                        Component.translatableWithFallback(
                                "smarttrades.filter.unknown_enchantment",
                                "Unknown enchantment: %s",
                                enchantment.get().toString()));
                return 0;
            }
        }

        final TradeFilter filter = new TradeFilter(item, enchantment);
        final PlayerTradeFilters filters = PlayerTradeFilters.shared();
        return switch (mutation) {
            case ADD ->
                    changed(
                            source,
                            filters.add(player, filter),
                            "added",
                            "already_added",
                            "Protected %s.",
                            "Already protected %s.",
                            filter);
            case REMOVE ->
                    changed(
                            source,
                            filters.remove(player, filter),
                            "removed",
                            "not_found",
                            "Removed protection for %s.",
                            "No protection existed for %s.",
                            filter);
            case TOGGLE -> {
                final PlayerTradeFilters.Change removed = filters.remove(player, filter);
                yield removed.changed()
                        ? changed(
                                source,
                                removed,
                                "removed",
                                "not_found",
                                "Removed protection for %s.",
                                "No protection existed for %s.",
                                filter)
                        : changed(
                                source,
                                filters.add(player, filter),
                                "added",
                                "already_added",
                                "Protected %s.",
                                "Already protected %s.",
                                filter);
            }
        };
    }

    private static int changed(
            final CommandSourceStack source,
            final PlayerTradeFilters.Change change,
            final String changedKey,
            final String unchangedKey,
            final String changedFallback,
            final String unchangedFallback,
            final TradeFilter filter) {
        if (change.changed() && !change.saved()) {
            return unsaved(source, changedFallback, filter.description().getString());
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "smarttrades.filter."
                                        + (change.changed() ? changedKey : unchangedKey),
                                change.changed() ? changedFallback : unchangedFallback,
                                filter.description()),
                false);
        return change.changed() ? 1 : 0;
    }

    private static int unsaved(
            final CommandSourceStack source, final String changedFallback, final String filter) {
        final String change = changedFallback.formatted(filter);
        return FEEDBACK.failure(
                source,
                "%s for this session, but %s could not be saved.",
                change.substring(0, change.length() - 1),
                PlayerTradeFilters.FILE_NAME);
    }

    private static int list(final CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final List<TradeFilter> filters =
                PlayerTradeFilters.shared().get(source.getPlayerOrException());
        if (filters.isEmpty()) {
            source.sendSuccess(
                    () ->
                            Component.translatableWithFallback(
                                    "smarttrades.filter.empty",
                                    "You have no protected villager trades."),
                    false);
            return 0;
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                "smarttrades.filter.list",
                                "Protected villager trades (%s):",
                                filters.size()),
                false);
        filters.forEach(
                filter ->
                        source.sendSuccess(
                                () ->
                                        Component.translatableWithFallback(
                                                "smarttrades.filter.entry",
                                                "- %s",
                                                filter.description()),
                                false));
        return filters.size();
    }

    private static int clear(final CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        final ServerPlayer player = source.getPlayerOrException();
        final PlayerTradeFilters.Change change = PlayerTradeFilters.shared().clear(player);
        if (change.changed() && !change.saved()) {
            return FEEDBACK.failure(
                    source,
                    "Cleared all protected villager trades for this session, but %s could not be saved.",
                    PlayerTradeFilters.FILE_NAME);
        }
        source.sendSuccess(
                () ->
                        Component.translatableWithFallback(
                                change.changed()
                                        ? "smarttrades.filter.cleared"
                                        : "smarttrades.filter.empty",
                                change.changed()
                                        ? "Cleared all protected villager trades."
                                        : "You have no protected villager trades."),
                false);
        return change.changed() ? 1 : 0;
    }

    private enum EnumMutation {
        ADD,
        REMOVE,
        TOGGLE
    }
}
