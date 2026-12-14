package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.help.ServerModHelpEntry;
import io.github.brainage04.brainagelib.help.ServerModHelpRegistry;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import io.github.brainage04.smarttrades.platform.ISmartTradesPlatform;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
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

    public static final int REROLL_BUTTON_X = 5;
    public static final int FILTER_BUTTON_X = 105;
    public static final int CONTROL_BUTTON_WIDTH = 96;
    public static final int CONTROL_BUTTON_HEIGHT = 20;

    private static final int NOVICE_LEVEL = 1;
    private static final int APPRENTICE_LEVEL = 2;
    private static final int JOURNEYMAN_LEVEL = 3;
    private static final int EXPERT_LEVEL = 4;
    private static final int MASTER_LEVEL = 5;

    private SmartTrades() {}

    public static Identifier of(final String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    record TradeContext(
            ResourceKey<VillagerProfession> profession, int villagerLevel, int tradeIndex) {
        private String professionName() {
            return titleCase(this.profession.identifier());
        }

        private String villagerLevelName() {
            return switch (this.villagerLevel) {
                case NOVICE_LEVEL -> "Novice";
                case APPRENTICE_LEVEL -> "Apprentice";
                case JOURNEYMAN_LEVEL -> "Journeyman";
                case EXPERT_LEVEL -> "Expert";
                case MASTER_LEVEL -> "Master";
                default -> "Level " + this.villagerLevel;
            };
        }
    }

    record EnchantmentChange(String enchantmentName, int oldLevel, int newLevel) {
        private String describe() {
            return this.enchantmentName
                    + " "
                    + this.oldLevel
                    + " -> "
                    + this.enchantmentName
                    + " "
                    + this.newLevel;
        }
    }

    record TradeModification(MerchantOffer offer, List<EnchantmentChange> changes) {
        boolean modified() {
            return !this.changes.isEmpty();
        }
    }

    static TradeModification maximizeTradeOffer(final MerchantOffer offer) {
        return maximizeTradeOffer(offer, true, true);
    }

    static TradeModification maximizeTradeOffer(
            final MerchantOffer offer, final boolean maxBookTrades, final boolean maxItemTrades) {
        if (offer == null) {
            return new TradeModification(null, List.of());
        }

        final ItemStack result = offer.getResult();
        final List<EnchantmentChange> changes = new ArrayList<>();

        if (maxBookTrades) {
            maximizeEnchantments(result, DataComponents.STORED_ENCHANTMENTS, changes);
        }
        if (maxItemTrades) {
            maximizeEnchantments(result, DataComponents.ENCHANTMENTS, changes);
        }

        return new TradeModification(offer, List.copyOf(changes));
    }

    static String buildTradeModificationLog(
            final TradeContext context, final List<EnchantmentChange> changes) {
        return "Modified enchants for Trade "
                + context.tradeIndex()
                + " with "
                + context.villagerLevelName()
                + " "
                + context.professionName()
                + " Villager - "
                + changes.stream()
                        .map(EnchantmentChange::describe)
                        .collect(Collectors.joining(", "));
    }

    public static void initialize(final ISmartTradesPlatform platform) {
        SmartTradesConfigManager.initialize(platform.configDirectory());
        platform.registerServerStarted(
                server ->
                        PlayerTradeFilters.shared()
                                .load(
                                        platform.configDirectory()
                                                .resolve(PlayerTradeFilters.FILE_NAME)));
        platform.registerServerStopping(server -> PlayerTradeFilters.shared().close());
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
            final ItemStack stack,
            final DataComponentType<ItemEnchantments> componentType,
            final List<EnchantmentChange> changes) {
        final ItemEnchantments enchantments =
                stack.getOrDefault(componentType, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return;
        }

        final ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(enchantments);
        boolean modified = false;
        for (Holder<Enchantment> enchantment : enchantments.keySet()) {
            final int oldLevel = enchantments.getLevel(enchantment);
            final int maxLevel = enchantment.value().getMaxLevel();
            if (oldLevel >= maxLevel) {
                continue;
            }

            mutable.set(enchantment, maxLevel);
            changes.add(new EnchantmentChange(enchantment.getRegisteredName(), oldLevel, maxLevel));
            modified = true;
        }

        if (modified) {
            stack.set(componentType, mutable.toImmutable());
        }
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

    public static void maximizeNewVillagerOffers(
            final Villager villager, final int firstOfferIndex) {
        final MerchantOffers offers = villager.getOffers();
        final ResourceKey<VillagerProfession> profession =
                villager.getVillagerData().profession().unwrapKey().orElse(VillagerProfession.NONE);
        final int villagerLevel = villager.getVillagerData().level();
        final SmartTradesConfig config = SmartTradesConfigManager.config();

        for (int i = Math.max(0, firstOfferIndex); i < offers.size(); i++) {
            final TradeModification modification =
                    maximizeTradeOffer(
                            offers.get(i),
                            config.maxEnchantedBookTrades(),
                            config.maxEnchantedItemTrades());
            if (modification.modified() && LOGGER.isDebugEnabled()) {
                LOGGER.debug(
                        buildTradeModificationLog(
                                new TradeContext(profession, villagerLevel, i + 1),
                                modification.changes()));
            }
        }
    }

    private static String titleCase(final Identifier identifier) {
        return Arrays.stream(identifier.getPath().split("_"))
                .filter(word -> !word.isEmpty())
                .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
                .collect(Collectors.joining(" "));
    }
}
