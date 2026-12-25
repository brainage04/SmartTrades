package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.feedback.ModFeedback;
import io.github.brainage04.brainagelib.help.ServerModHelpEntry;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import io.github.brainage04.brainagelib.platform.IServerPlatform;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SmartTrades {
    public static final String MOD_ID = "smarttrades";
    public static final String MOD_NAME = "SmartTrades";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);
    static final ModFeedback FEEDBACK = ModFeedback.create(MOD_NAME);

    public static final int REROLL_BUTTON_X = 5;
    public static final int FILTER_BUTTON_X = 105;
    public static final int CONTROL_BUTTON_WIDTH = 96;
    public static final int CONTROL_BUTTON_HEIGHT = 20;

    /** Between the trading screen and the buttons below it. */
    public static final int CONTROL_BUTTON_GAP = 4;

    private SmartTrades() {}

    public static Identifier of(final String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    static void maximizeTradeOffer(
            final MerchantOffer offer, final boolean maxBookTrades, final boolean maxItemTrades) {
        if (maxBookTrades) {
            maximizeEnchantments(offer.getResult(), DataComponents.STORED_ENCHANTMENTS);
        }
        if (maxItemTrades) {
            maximizeEnchantments(offer.getResult(), DataComponents.ENCHANTMENTS);
        }
    }

    public static void initialize() {
        final IServerPlatform platform = IServerPlatform.get();
        SmartTradesConfigManager.initialize(platform.configDirectory());
        platform.onRegisterCommands(
                (dispatcher, context, selection) -> SmartTradesCommands.register(dispatcher));
        platform.onServerStarted(
                server ->
                        PlayerTradeFilters.shared()
                                .load(
                                        platform.configDirectory()
                                                .resolve(PlayerTradeFilters.FILE_NAME)));
        platform.onServerStopping(server -> PlayerTradeFilters.shared().close());
        ServerModHelpRegistry.register(
                new ServerModHelpEntry(
                        MOD_ID,
                        MOD_NAME,
                        "Raises new villager enchantments to their maximum level, and rerolls"
                                + " untraded villagers unless they offer a trade you protect.",
                        "/smarttrades help",
                        "/smarttrades config"));
        LOGGER.info("{} initialized.", MOD_NAME);
    }

    private static void maximizeEnchantments(
            final ItemStack stack, final DataComponentType<ItemEnchantments> componentType) {
        final ItemEnchantments enchantments =
                stack.getOrDefault(componentType, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return;
        }

        final ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(enchantments);
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            mutable.upgrade(enchantment, enchantment.value().getMaxLevel());
        }
        stack.set(componentType, mutable.toImmutable());
    }

    /**
     * The level a trade's enchantment is rolled at. Vanilla draws the level and prices it in the
     * same place, so a level raised here is also the level the price is worked out at
     * (EnchantRandomlyFunction.java:91-98). The roll happens while the trade's stack is still a
     * plain book, which EnchantRandomlyFunction turns into an enchanted book with stored
     * enchantments (EnchantRandomlyFunction.java:91-96, EnchantmentHelper.java:80-82), so both book
     * items select the book setting.
     */
    public static int maxTradeLevel(
            final ItemStack stack, final int rolledLevel, final int maxLevel) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean maximize =
                stack.is(Items.BOOK) || stack.is(Items.ENCHANTED_BOOK)
                        ? config.maxEnchantedBookTrades()
                        : config.maxEnchantedItemTrades();
        return maximize ? maxLevel : rolledLevel;
    }

    /**
     * What an item's enchantments add to its price. Vanilla adds the enchanting level it rolled
     * (EnchantWithLevelsFunction.java:77-84). A raised enchantment adds at least the enchanting
     * level it needs, which is the one that Enchantment.getMinCost gives for its maximum. The trade
     * itself keeps the price at one stack (TradeCost.java:35).
     */
    public static int itemTradeCost(final ItemStack stack, final int rolledCost) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        if (!config.raiseEnchantedItemPrices() || !config.maxEnchantedItemTrades()) {
            return rolledCost;
        }
        int cost = rolledCost;
        for (final Object2IntMap.Entry<Holder<Enchantment>> entry :
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                        .entrySet()) {
            final Enchantment enchantment = entry.getKey().value();
            if (entry.getIntValue() < enchantment.getMaxLevel()) {
                cost = Math.max(cost, enchantment.getMinCost(enchantment.getMaxLevel()));
            }
        }
        return cost;
    }

    public static void maximizeNewVillagerOffers(
            final Villager villager, final int firstOfferIndex) {
        final MerchantOffers offers = villager.getOffers();
        final SmartTradesConfig config = SmartTradesConfigManager.config();

        for (int i = firstOfferIndex; i < offers.size(); i++) {
            maximizeTradeOffer(
                    offers.get(i),
                    config.maxEnchantedBookTrades(),
                    config.maxEnchantedItemTrades());
        }
    }
}
