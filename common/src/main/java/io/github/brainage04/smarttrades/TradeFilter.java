package io.github.brainage04.smarttrades;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public record TradeFilter(Identifier item, Optional<Identifier> enchantment) {
    static final Identifier ENCHANTED_BOOK = BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK);

    public static TradeFilter fromStack(final ItemStack stack) {
        final Identifier item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        final Optional<Identifier> enchantment =
                firstEnchantment(
                                stack.getOrDefault(
                                        DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY))
                        .or(
                                () ->
                                        firstEnchantment(
                                                stack.getOrDefault(
                                                        DataComponents.ENCHANTMENTS,
                                                        ItemEnchantments.EMPTY)));
        return new TradeFilter(item, enchantment);
    }

    public boolean matches(final ItemStack stack) {
        if (!this.item.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            return false;
        }
        return this.enchantment.isEmpty()
                || containsEnchantment(
                        stack.getOrDefault(
                                DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY),
                        this.enchantment.get())
                || containsEnchantment(
                        stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY),
                        this.enchantment.get());
    }

    public String commandArguments() {
        return this.item + this.enchantment.map(id -> " " + id).orElse("");
    }

    /** A book is known by its enchantment. */
    Component shortName(final HolderLookup.Provider registries) {
        return this.item.equals(ENCHANTED_BOOK) && this.enchantment.isPresent()
                ? enchantmentName(registries, this.enchantment.get())
                : this.description(registries);
    }

    /** The game's own names. An ID is left only for content that is no longer installed. */
    public Component description(final HolderLookup.Provider registries) {
        final Component itemName =
                BuiltInRegistries.ITEM
                        .getOptional(this.item)
                        .map(found -> new ItemStack(found).getHoverName())
                        .orElseGet(() -> Component.literal(this.item.toString()));
        if (this.enchantment.isEmpty()) {
            return itemName;
        }
        final Component enchantmentName = enchantmentName(registries, this.enchantment.get());
        if (this.item.equals(ENCHANTED_BOOK)) {
            return bookName(enchantmentName);
        }
        return Component.translatableWithFallback(
                "smarttrades.filter.enchanted", "%s (%s)", itemName, enchantmentName);
    }

    static Component bookName(final Component enchantment) {
        return Component.translatableWithFallback("smarttrades.trade.book", "%s book", enchantment);
    }

    static Component enchantmentName(final HolderLookup.Provider registries, final Identifier id) {
        return registries
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, id))
                .<Component>map(enchantment -> enchantment.value().description())
                .orElseGet(() -> Component.literal(id.toString()));
    }

    /** {@code Mending (minecraft:mending)}, for an ID that the player types or edits. */
    private static Component nameAndId(final HolderLookup.Provider registries, final String id) {
        final Component name = enchantmentName(registries, Identifier.parse(id));
        return name.getString().equals(id)
                ? name
                : Component.empty().append(name).append(" (" + id + ")");
    }

    static Component enchantmentNames(
            final HolderLookup.Provider registries, final List<Identifier> ids) {
        return list(ids, id -> enchantmentName(registries, id));
    }

    static Component namesAndIds(final HolderLookup.Provider registries, final List<String> ids) {
        return list(ids, id -> nameAndId(registries, id));
    }

    /** The game's own separator is grey, and a list has the colour of its line. */
    private static <T> Component list(final List<T> ids, final Function<T, Component> name) {
        return ComponentUtils.formatList(
                ids, Component.literal(ComponentUtils.DEFAULT_SEPARATOR_TEXT), name);
    }

    private static Optional<Identifier> firstEnchantment(final ItemEnchantments enchantments) {
        return enchantments.keySet().stream()
                .map(Holder<Enchantment>::unwrapKey)
                .flatMap(Optional::stream)
                .map(key -> key.identifier())
                .sorted()
                .findFirst();
    }

    private static boolean containsEnchantment(
            final ItemEnchantments enchantments, final Identifier expected) {
        return enchantments.keySet().stream()
                .map(Holder<Enchantment>::unwrapKey)
                .flatMap(Optional::stream)
                .anyMatch(key -> key.identifier().equals(expected));
    }
}
