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
 * gray and the new one white. Pointing at an item shows it with every enchantment.
 */
final class RerollAnswer {
    private static final String ARROW = "\u2192 ";
    private static final String FOR = "for ";

    /**
     * The chat's default width in pixels (ChatComponent.java:416-420). The server has neither the
     * client's chat nor its font.
     */
    private static final int CHAT_WIDTH = 320;

    /**
     * The letters of the game's font that are not 6 pixels wide, each at the index of its width.
     * SmartTradesClientGameTest compares them with the client's own.
     */
    private static final List<String> LETTERS_BY_WIDTH =
            List.of("", "", "!,.:;i|'", "l`", " It()[]\"*{}", "fk<>", "", "@~");

    private static final int LETTER_WIDTH = 6;
    private static final int OTHER_WIDTH = 9;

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
            final List<List<Component>> parts;
            if (index >= before.size()) {
                parts =
                        List.of(
                                this.trade(
                                        after.get(index), "New trade! ", "", ChatFormatting.WHITE));
            } else if (index >= after.size()) {
                parts = List.of(this.trade(before.get(index), "", " (gone)", ChatFormatting.GRAY));
            } else {
                parts = this.change(before.get(index), after.get(index));
            }
            rows.row(AnswerRows.Cell.of(name, inLines(name, parts)));
        }
        this.unlistedBook(before, after).ifPresent(book -> rows.links(List.of(this.keep(book))));
        return rows;
    }

    /** The parts of a line, which breaks between two of them first, and else within one. */
    private List<List<Component>> change(final MerchantOffer before, final MerchantOffer after) {
        final boolean sameItem = ItemStack.matches(before.getResult(), after.getResult());
        // Rerolled offers are fresh and have no demand or special price yet, while offers from a
        // screen that was opened carry that player's price changes. Compare the trades' own prices.
        final boolean samePrice =
                ItemStack.matches(before.getBaseCostA(), after.getBaseCostA())
                        && ItemStack.matches(extraCost(before), extraCost(after));
        if (sameItem && samePrice) {
            return List.of(this.trade(after, "", " (unchanged)", ChatFormatting.GRAY));
        }
        final boolean sameKindOfPrice =
                ItemStack.isSameItemSameComponents(before.getBaseCostA(), after.getBaseCostA())
                        && ItemStack.matches(extraCost(before), extraCost(after));
        if (!sameItem && !sameKindOfPrice) {
            final List<Component> now = this.trade(after, "", "", ChatFormatting.WHITE);
            return List.of(
                    this.trade(before, "", "", ChatFormatting.GRAY),
                    List.of(arrow().append(now.getFirst()), now.getLast()));
        }
        final List<List<Component>> parts = new ArrayList<>();
        final Component item = in(ChatFormatting.WHITE, this.item(after.getResult()));
        if (sameItem) {
            parts.add(List.of(item));
        } else {
            parts.add(
                    List.of(
                            in(
                                    ChatFormatting.GRAY,
                                    this.changedItem(before.getResult(), after.getResult()))));
            parts.add(List.of(arrow().append(item)));
        }
        final MutableComponent price = in(ChatFormatting.WHITE, Component.literal(FOR));
        final Component now = in(ChatFormatting.WHITE, price(after));
        if (samePrice) {
            parts.add(List.of(price.append(now)));
        } else if (sameKindOfPrice) {
            final Component old = Component.literal(before.getBaseCostA().getCount() + " ");
            parts.add(
                    List.of(
                            price.append(in(ChatFormatting.GRAY, old))
                                    .append(arrow())
                                    .append(now)));
        } else {
            parts.add(List.of(price.append(in(ChatFormatting.GRAY, price(before)))));
            parts.add(List.of(arrow().append(now)));
        }
        return parts;
    }

    /** A whole trade: the item, and what it costs. */
    private List<Component> trade(
            final MerchantOffer offer,
            final String start,
            final String end,
            final ChatFormatting color) {
        return List.of(
                in(color, Component.literal(start).append(this.item(offer.getResult()))),
                in(color, Component.literal(FOR).append(price(offer)).append(end)));
    }

    private static MutableComponent price(final MerchantOffer offer) {
        final MutableComponent price = Component.empty().append(amount(offer.getBaseCostA()));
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
        // The game's gray would hide which side is the new one.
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

    private static MutableComponent in(final ChatFormatting color, final Component text) {
        return Component.empty().append(text).withStyle(color);
    }

    private static MutableComponent arrow() {
        return Component.empty().append(in(ChatFormatting.GRAY, Component.literal(ARROW)));
    }

    /**
     * The game starts a line that it wraps with a space (ComponentRenderUtils.java:18,33), so a
     * long one is broken here.
     */
    static Component inLines(final Component name, final List<List<Component>> parts) {
        final MutableComponent text = Component.empty();
        int width = width(name.getString() + ": ");
        for (int index = 0; index < parts.size(); index++) {
            final List<Component> part = parts.get(index);
            int needed = part.stream().mapToInt(RerollAnswer::widthWithSpace).sum();
            for (final Component piece : part) {
                if (index > 0 || piece != part.getFirst()) {
                    final boolean fits = width + needed <= CHAT_WIDTH;
                    if (fits) {
                        text.append(" ");
                        width += width(' ');
                    } else {
                        text.append("\n");
                        width = 0;
                    }
                }
                text.append(piece);
                width += width(piece.getString());
                // Within a part, only the next piece has to fit.
                needed = widthWithSpace(part.getLast());
            }
        }
        return text;
    }

    private static int widthWithSpace(final Component text) {
        return width(' ') + width(text.getString());
    }

    /** At least the width that the client's font gives the text. */
    static int width(final String text) {
        return text.chars().map(RerollAnswer::width).sum();
    }

    private static int width(final int character) {
        for (int width = 0; width < LETTERS_BY_WIDTH.size(); width++) {
            if (LETTERS_BY_WIDTH.get(width).indexOf(character) >= 0) {
                return width;
            }
        }
        return character > '~' ? OTHER_WIDTH : LETTER_WIDTH;
    }
}
