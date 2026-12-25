package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.feedback.AnswerRows;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * What a reroll changed, trade by trade. Pointing at a trade shows the item itself, with every
 * enchantment.
 */
final class RerollAnswer {
    private final HolderLookup.RegistryLookup<Enchantment> enchantments;

    RerollAnswer(final HolderLookup.Provider registries) {
        this.enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
    }

    AnswerRows rows(final List<MerchantOffer> before, final List<MerchantOffer> after) {
        final AnswerRows rows =
                AnswerRows.create()
                        .heading(
                                Component.translatableWithFallback(
                                        "smarttrades.reroll.changes", "New trades:"));
        for (int index = 0; index < Math.max(before.size(), after.size()); index++) {
            if (index >= before.size()) {
                rows.text(
                        Component.translatableWithFallback(
                                "smarttrades.reroll.new",
                                "New trade! %s",
                                this.trade(after.get(index))));
            } else if (index >= after.size()) {
                rows.row(
                        AnswerRows.Cell.of(
                                Component.translatableWithFallback(
                                        "smarttrades.reroll.gone", "Gone"),
                                this.trade(before.get(index))));
            } else {
                rows.change(this.trade(before.get(index)), this.trade(after.get(index)));
            }
        }
        return rows;
    }

    private Component trade(final MerchantOffer offer) {
        final MutableComponent item =
                this.item(offer.getResult())
                        .withStyle(
                                style ->
                                        style.withHoverEvent(
                                                new HoverEvent.ShowItem(
                                                        ItemStackTemplate.fromNonEmptyStack(
                                                                offer.getResult()))));
        final MutableComponent trade =
                Component.translatableWithFallback(
                        "smarttrades.trade.for", "%s for %s", item, amount(offer.getCostA()));
        final ItemStack extra = offer.getCostB();
        // A librarian always wants a book for an enchanted one, so that is not worth the room.
        if (extra.isEmpty()
                || extra.is(Items.BOOK)
                        && extra.getCount() == 1
                        && offer.getResult().is(Items.ENCHANTED_BOOK)) {
            return trade;
        }
        return trade.append(" + ").append(amount(extra));
    }

    private MutableComponent item(final ItemStack stack) {
        final ItemEnchantments held = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        if (held.isEmpty()) {
            return stack.getCount() == 1 && !stack.is(Items.EMERALD)
                    ? stack.getHoverName().copy()
                    : amount(stack);
        }
        final MutableComponent name = this.firstEnchantment(held);
        if (held.size() > 1) {
            name.append(" +" + (held.size() - 1));
        }
        return stack.is(Items.ENCHANTED_BOOK)
                ? TradeFilter.bookName(name).copy()
                : Component.empty().append(name).append(" ").append(stack.getHoverName());
    }

    /** The one that the item's own tooltip shows first. */
    private MutableComponent firstEnchantment(final ItemEnchantments held) {
        final Holder<Enchantment> first =
                this.enchantments.get(EnchantmentTags.TOOLTIP_ORDER).stream()
                        .flatMap(order -> order.stream())
                        .filter(enchantment -> held.getLevel(enchantment) > 0)
                        .findFirst()
                        .orElseGet(() -> held.keySet().iterator().next());
        // The game's grey would hide which side is the new one.
        return Enchantment.getFullname(first, held.getLevel(first))
                .copy()
                .withStyle(style -> style.withColor((TextColor) null));
    }

    private static MutableComponent amount(final ItemStack stack) {
        if (stack.is(Items.EMERALD) && stack.getCount() > 1) {
            return Component.translatableWithFallback(
                    "smarttrades.trade.emeralds", "%s Emeralds", stack.getCount());
        }
        return Component.literal(stack.getCount() + " ").append(stack.getHoverName());
    }
}
