package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.feedback.AnswerRows;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jetbrains.annotations.Nullable;

/**
 * What a reroll changed, one line for each trade. A line has to fit the chat's default width of 320
 * pixels, so emeralds are a picture, an item is named once when both sides sell it, and pointing at
 * a trade shows the item itself.
 */
final class RerollAnswer {
    private static final AtlasSprite EMERALD =
            new AtlasSprite(AtlasIds.ITEMS, Identifier.withDefaultNamespace("item/emerald"));

    private final HolderLookup.RegistryLookup<Enchantment> enchantments;

    RerollAnswer(final HolderLookup.Provider registries) {
        this.enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
    }

    static AnswerRows of(
            final HolderLookup.Provider registries,
            final List<MerchantOffer> before,
            final List<MerchantOffer> after) {
        final RerollAnswer answer = new RerollAnswer(registries);
        final AnswerRows rows =
                AnswerRows.create()
                        .heading(
                                Component.translatableWithFallback(
                                        "smarttrades.reroll.changes", "New trades:"));
        for (int index = 0; index < Math.max(before.size(), after.size()); index++) {
            final MerchantOffer old = index < before.size() ? before.get(index) : null;
            final MerchantOffer now = index < after.size() ? after.get(index) : null;
            rows.change(answer.trade(old, null), answer.trade(now, old));
        }
        return rows;
    }

    /** One side of a line. With {@code previous}, only what differs from it is named. */
    Component trade(final @Nullable MerchantOffer offer, final @Nullable MerchantOffer previous) {
        if (offer == null) {
            return Component.translatableWithFallback("smarttrades.trade.nothing", "nothing");
        }
        if (previous != null && isSame(offer, previous)) {
            return Component.translatableWithFallback("smarttrades.trade.same", "the same");
        }
        final ItemStack cost = offer.getCostA();
        final MutableComponent item =
                this.item(
                                offer.getResult(),
                                previous == null ? ItemStack.EMPTY : previous.getResult())
                        .withStyle(
                                style ->
                                        style.withHoverEvent(
                                                new HoverEvent.ShowItem(
                                                        ItemStackTemplate.fromNonEmptyStack(
                                                                offer.getResult()))));
        final MutableComponent trade =
                cost.is(Items.EMERALD)
                        ? Component.empty().append(item).append(" ").append(amount(cost))
                        : Component.translatableWithFallback(
                                "smarttrades.trade.for", "%s for %s", item, amount(cost));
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

    private static boolean isSame(final MerchantOffer offer, final MerchantOffer previous) {
        return ItemStack.matches(offer.getResult(), previous.getResult())
                && ItemStack.matches(offer.getCostA(), previous.getCostA())
                && ItemStack.matches(offer.getCostB(), previous.getCostB());
    }

    private MutableComponent item(final ItemStack stack, final ItemStack previous) {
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
        if (stack.is(previous.getItem())
                && !EnchantmentHelper.getEnchantmentsForCrafting(previous).isEmpty()) {
            return name;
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
        final MutableComponent count = Component.literal(Integer.toString(stack.getCount()));
        if (!stack.is(Items.EMERALD)) {
            return count.append(" ").append(stack.getHoverName());
        }
        final Component word =
                stack.getCount() == 1
                        ? Component.translatableWithFallback(
                                "smarttrades.trade.emerald", " emerald")
                        : Component.translatableWithFallback(
                                "smarttrades.trade.emeralds", " emeralds");
        return count.append(Component.object(EMERALD, word));
    }
}
