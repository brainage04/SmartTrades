package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.feedback.AnswerRows;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * What a reroll changed, trade by trade. Only a part that changed gets an arrow, with the old one
 * grey and the new one white. Pointing at an item shows it with every enchantment.
 */
final class RerollAnswer {
    private static final String ARROW = "\u2192 ";

    /** The chat's default width in pixels (ChatComponent.java:416-420). */
    private static final int CHAT_WIDTH = 320;

    private final ServerPlayer player;
    private final HolderLookup.RegistryLookup<Enchantment> enchantments;

    RerollAnswer(final ServerPlayer player) {
        this.player = player;
        this.enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
    }

    AnswerRows rows(final List<MerchantOffer> before, final List<MerchantOffer> after) {
        final AnswerRows rows =
                AnswerRows.create()
                        .heading(
                                Component.translatableWithFallback(
                                        "smarttrades.reroll.changes", "New trades:"));
        final int trades = Math.max(before.size(), after.size());
        for (int index = 0; index < trades; index++) {
            final Component name =
                    Component.translatableWithFallback(
                            "smarttrades.reroll.trade", "Trade %s/%s", index + 1, trades);
            final List<Component> parts;
            if (index >= before.size()) {
                parts =
                        List.of(
                                white(
                                        Component.translatableWithFallback(
                                                "smarttrades.reroll.new",
                                                "New trade! %s",
                                                this.trade(after.get(index)))));
            } else if (index >= after.size()) {
                parts =
                        List.of(
                                grey(
                                        Component.translatableWithFallback(
                                                "smarttrades.reroll.gone",
                                                "%s (gone)",
                                                this.trade(before.get(index)))));
            } else {
                parts = this.change(before.get(index), after.get(index));
            }
            rows.row(AnswerRows.Cell.of(name, inLines(name, parts)));
        }
        this.unlistedBook(before, after).ifPresent(book -> rows.links(List.of(this.keep(book))));
        return rows;
    }

    /** The parts of a line, before each of which it may break. */
    private List<Component> change(final MerchantOffer before, final MerchantOffer after) {
        final boolean sameItem = ItemStack.matches(before.getResult(), after.getResult());
        final boolean samePrice =
                ItemStack.matches(before.getCostA(), after.getCostA())
                        && ItemStack.matches(extraCost(before), extraCost(after));
        if (sameItem && samePrice) {
            return List.of(
                    grey(
                            Component.translatableWithFallback(
                                    "smarttrades.reroll.unchanged",
                                    "%s (unchanged)",
                                    this.trade(after))));
        }
        final boolean sameKindOfPrice =
                ItemStack.isSameItemSameComponents(before.getCostA(), after.getCostA())
                        && ItemStack.matches(extraCost(before), extraCost(after));
        if (!sameItem && !sameKindOfPrice) {
            return List.of(grey(this.trade(before)), arrow().append(white(this.trade(after))));
        }
        final List<Component> parts = new ArrayList<>();
        if (sameItem) {
            parts.add(white(this.item(after.getResult())));
        } else {
            parts.add(grey(this.changedItem(before.getResult(), after.getResult())));
            parts.add(arrow().append(white(this.item(after.getResult()))));
        }
        final MutableComponent price =
                white(Component.translatableWithFallback("smarttrades.reroll.for", "for "));
        if (samePrice) {
            parts.add(price.append(price(after)));
        } else if (sameKindOfPrice) {
            parts.add(
                    price.append(grey(Component.literal(before.getCostA().getCount() + " ")))
                            .append(arrow())
                            .append(price(after)));
        } else {
            parts.add(price.append(grey(price(before))));
            parts.add(arrow().append(white(price(after))));
        }
        return parts;
    }

    private Component trade(final MerchantOffer offer) {
        return Component.translatableWithFallback(
                "smarttrades.trade.for", "%s for %s", this.item(offer.getResult()), price(offer));
    }

    private static MutableComponent price(final MerchantOffer offer) {
        final MutableComponent price = Component.empty().append(amount(offer.getCostA()));
        final ItemStack extra = extraCost(offer);
        return extra.isEmpty() ? price : price.append(" + ").append(amount(extra));
    }

    /** A librarian always wants a book for an enchanted one, so that is not worth the room. */
    private static ItemStack extraCost(final MerchantOffer offer) {
        final ItemStack extra = offer.getCostB();
        return extra.is(Items.BOOK)
                        && extra.getCount() == 1
                        && offer.getResult().is(Items.ENCHANTED_BOOK)
                ? ItemStack.EMPTY
                : extra;
    }

    private Component item(final ItemStack stack) {
        final ItemEnchantments held = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        final Component name;
        if (!held.isEmpty()) {
            final Component enchantment = this.enchantment(held);
            name =
                    stack.is(Items.ENCHANTED_BOOK)
                            ? TradeFilter.bookName(enchantment)
                            : Component.empty()
                                    .append(enchantment)
                                    .append(" ")
                                    .append(stack.getHoverName());
        } else if (stack.getCount() == 1 && !stack.is(Items.EMERALD)) {
            name = stack.getHoverName();
        } else {
            name = amount(stack);
        }
        return withHover(name, stack);
    }

    /** The old item, without a name that the new one repeats. */
    private Component changedItem(final ItemStack before, final ItemStack after) {
        final ItemEnchantments held = EnchantmentHelper.getEnchantmentsForCrafting(before);
        if (!before.is(after.getItem())
                || held.isEmpty()
                || EnchantmentHelper.getEnchantmentsForCrafting(after).isEmpty()) {
            return this.item(before);
        }
        return withHover(this.enchantment(held), before);
    }

    private static Component withHover(final Component name, final ItemStack stack) {
        return Component.empty()
                .append(name)
                .withStyle(
                        style ->
                                style.withHoverEvent(
                                        new HoverEvent.ShowItem(
                                                ItemStackTemplate.fromNonEmptyStack(stack))));
    }

    /** The one that the item's own tooltip shows first, and how many more there are. */
    private Component enchantment(final ItemEnchantments held) {
        final Holder<Enchantment> first =
                this.enchantments.get(EnchantmentTags.TOOLTIP_ORDER).stream()
                        .flatMap(order -> order.stream())
                        .filter(enchantment -> held.getLevel(enchantment) > 0)
                        .findFirst()
                        .orElseGet(() -> held.keySet().iterator().next());
        // The game's grey would hide which side is the new one.
        final MutableComponent name =
                Enchantment.getFullname(first, held.getLevel(first))
                        .copy()
                        .withStyle(style -> style.withColor((TextColor) null));
        return held.size() == 1 ? name : name.append(" +" + (held.size() - 1));
    }

    private static Component amount(final ItemStack stack) {
        if (stack.is(Items.EMERALD) && stack.getCount() > 1) {
            return Component.translatableWithFallback(
                    "smarttrades.trade.emeralds", "%s Emeralds", stack.getCount());
        }
        return Component.literal(stack.getCount() + " ").append(stack.getHoverName());
    }

    private Optional<ItemStack> unlistedBook(
            final List<MerchantOffer> before, final List<MerchantOffer> after) {
        for (int index = 0; index < after.size(); index++) {
            final ItemStack book = after.get(index).getResult();
            if (!book.is(Items.ENCHANTED_BOOK)
                    || TradeFilter.fromStack(book).enchantment().isEmpty()
                    || index < before.size()
                            && ItemStack.matches(before.get(index).getResult(), book)) {
                continue;
            }
            final MerchantOffers offer = new MerchantOffers();
            offer.add(after.get(index));
            if (PlayerTradeFilters.shared().protectedBy(this.player, offer).isEmpty()) {
                return Optional.of(book);
            }
        }
        return Optional.empty();
    }

    private AnswerRows.Link keep(final ItemStack book) {
        final TradeFilter filter = TradeFilter.fromStack(book);
        return AnswerRows.Link.run(
                "Keep " + filter.shortName(this.player.registryAccess()).getString(),
                "/smarttrades filter add " + filter.commandArguments(),
                "Put it on your keep list, so that a reroll stops at it");
    }

    private static MutableComponent grey(final Component text) {
        return Component.empty().append(text).withStyle(ChatFormatting.GRAY);
    }

    private static MutableComponent white(final Component text) {
        return Component.empty().append(text).withStyle(ChatFormatting.WHITE);
    }

    private static MutableComponent arrow() {
        return Component.empty().append(grey(Component.literal(ARROW)));
    }

    /** The game starts a line that it wraps with a space, so a long one is broken here. */
    private static Component inLines(final Component name, final List<Component> parts) {
        final MutableComponent text = Component.empty();
        int width = width(name.getString() + ": ");
        for (int index = 0; index < parts.size(); index++) {
            final int added = width(" " + parts.get(index).getString());
            if (index > 0) {
                final boolean fits = width + added <= CHAT_WIDTH;
                text.append(fits ? " " : "\n");
                width = fits ? width : 0;
            }
            text.append(parts.get(index));
            width += added;
        }
        return text;
    }

    /** At least the width in the game's own font, whose letters take up to 6 pixels. */
    private static int width(final String text) {
        return text.chars()
                .map(
                        character ->
                                switch (character) {
                                    case '!', ',', '.', ':', ';', 'i', '|' -> 2;
                                    case '\'', 'l' -> 3;
                                    case ' ', 'I', 't', '(', ')', '[', ']' -> 4;
                                    case 'f', 'k' -> 5;
                                    default -> character < 128 ? 6 : 9;
                                })
                .sum();
    }
}
