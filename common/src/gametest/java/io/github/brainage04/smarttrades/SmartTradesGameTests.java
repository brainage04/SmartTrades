package io.github.brainage04.smarttrades;

import com.google.common.collect.ImmutableSet;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.gametest.CommandAnswers;
import io.github.brainage04.brainagelib.gametest.GameTestPlayer;
import io.github.brainage04.smarttrades.config.EnumSmartTradesSetting;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import io.github.brainage04.smarttrades.gametest.ServerGameTest;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.TradeSet;
import net.minecraft.world.item.trading.TradeSets;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.functions.EnchantRandomlyFunction;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.phys.Vec3;

public final class SmartTradesGameTests {
    private SmartTradesGameTests() {}

    @ServerGameTest(maxTicks = 40)
    public static void generatedVillagerTradesAreMaxed(final GameTestHelper helper) {
        helper.runAtTickTime(
                1,
                () -> {
                    final ServerLevel level = helper.getLevel();

                    final boolean foundBookTrade =
                            generatedTradesHaveOnlyMaxedEnchantments(
                                    helper,
                                    level,
                                    VillagerProfession.LIBRARIAN,
                                    1,
                                    DataComponents.STORED_ENCHANTMENTS);
                    final boolean foundItemTrade =
                            generatedTradesHaveOnlyMaxedEnchantments(
                                    helper,
                                    level,
                                    VillagerProfession.WEAPONSMITH,
                                    5,
                                    DataComponents.ENCHANTMENTS);

                    helper.assertTrue(
                            foundBookTrade, "Expected at least one generated enchanted book trade");
                    helper.assertTrue(
                            foundItemTrade, "Expected at least one generated enchanted item trade");
                    helper.succeed();
                });
    }

    @ServerGameTest
    public static void settingsIndependentlyControlBookAndItemTradeOutputs(
            final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final var enchantmentRegistry =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> sharpness =
                enchantmentRegistry.wrapAsHolder(
                        enchantmentRegistry.getValueOrThrow(Enchantments.SHARPNESS));

        final ItemStack book =
                enchantedStack(
                        new ItemStack(Items.ENCHANTED_BOOK),
                        DataComponents.STORED_ENCHANTMENTS,
                        sharpness);
        final ItemStack sword =
                enchantedStack(
                        new ItemStack(Items.DIAMOND_SWORD), DataComponents.ENCHANTMENTS, sharpness);
        final MerchantOffer bookOffer =
                new MerchantOffer(new ItemCost(Items.EMERALD), book, 1, 1, 0.0F);
        final MerchantOffer swordOffer =
                new MerchantOffer(new ItemCost(Items.EMERALD), sword, 1, 1, 0.0F);

        SmartTrades.maximizeTradeOffer(bookOffer, false, true);
        SmartTrades.maximizeTradeOffer(swordOffer, true, false);
        helper.assertTrue(
                enchantmentLevel(bookOffer, DataComponents.STORED_ENCHANTMENTS, sharpness) == 1,
                "The book setting must leave enchanted books unchanged when disabled");
        helper.assertTrue(
                enchantmentLevel(swordOffer, DataComponents.ENCHANTMENTS, sharpness) == 1,
                "The item setting must leave enchanted items unchanged when disabled");

        SmartTrades.maximizeTradeOffer(bookOffer, true, false);
        SmartTrades.maximizeTradeOffer(swordOffer, false, true);
        helper.assertTrue(
                enchantmentLevel(bookOffer, DataComponents.STORED_ENCHANTMENTS, sharpness)
                        == sharpness.value().getMaxLevel(),
                "The book setting must maximize enchanted books when enabled");
        helper.assertTrue(
                enchantmentLevel(swordOffer, DataComponents.ENCHANTMENTS, sharpness)
                        == sharpness.value().getMaxLevel(),
                "The item setting must maximize enchanted items when enabled");

        final int aboveMaximum = sharpness.value().getMaxLevel() + 5;
        final MerchantOffer overMaxBookOffer =
                new MerchantOffer(
                        new ItemCost(Items.EMERALD),
                        enchantedStack(
                                new ItemStack(Items.ENCHANTED_BOOK),
                                DataComponents.STORED_ENCHANTMENTS,
                                sharpness,
                                aboveMaximum),
                        1,
                        1,
                        0.0F);
        final MerchantOffer overMaxSwordOffer =
                new MerchantOffer(
                        new ItemCost(Items.EMERALD),
                        enchantedStack(
                                new ItemStack(Items.DIAMOND_SWORD),
                                DataComponents.ENCHANTMENTS,
                                sharpness,
                                aboveMaximum),
                        1,
                        1,
                        0.0F);
        SmartTrades.maximizeTradeOffer(overMaxBookOffer, true, true);
        SmartTrades.maximizeTradeOffer(overMaxSwordOffer, true, true);
        helper.assertTrue(
                enchantmentLevel(overMaxBookOffer, DataComponents.STORED_ENCHANTMENTS, sharpness)
                        == aboveMaximum,
                "Book levels above the maximum must not be lowered");
        helper.assertTrue(
                enchantmentLevel(overMaxSwordOffer, DataComponents.ENCHANTMENTS, sharpness)
                        == aboveMaximum,
                "Item levels above the maximum must not be lowered");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void bookTradePriceFollowsTheMaxLevelFormula(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final Holder<Enchantment> sharpness =
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS);
        final int maxLevel = sharpness.value().getMaxLevel();
        final Villager villager =
                createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
        final TradePriceRandom random =
                new TradePriceRandom(
                        sharpness.value().getMaxLevel() - sharpness.value().getMinLevel() + 1);
        final LootContext context =
                new LootContext.Builder(
                                new LootParams.Builder(level)
                                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                                        .withParameter(LootContextParams.THIS_ENTITY, villager)
                                        .withParameter(
                                                LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED,
                                                Unit.INSTANCE)
                                        .create(LootContextParamSets.VILLAGER_TRADE))
                        .withOptionalRandomSource(random)
                        .create(java.util.Optional.empty());
        final LootItemFunction function =
                EnchantRandomlyFunction.randomEnchantment()
                        .withEnchantment(sharpness)
                        .includeAdditionalCostComponent()
                        .build();

        final ItemStack book = function.apply(new ItemStack(Items.BOOK), context);

        helper.assertTrue(
                book.is(Items.ENCHANTED_BOOK),
                "The trade's enchantment function must produce an enchanted book");
        helper.assertTrue(
                enchantmentLevel(book, DataComponents.STORED_ENCHANTMENTS, sharpness) == maxLevel,
                "A trade's enchanted book must be rolled at the maximum level");
        helper.assertTrue(
                random.lastBound == 5 + maxLevel * 10,
                "The emerald price must be drawn for the maximum level, so its bound must be "
                        + (5 + maxLevel * 10)
                        + " but vanilla drew "
                        + random.lastBound);
        helper.assertTrue(
                book.getOrDefault(DataComponents.ADDITIONAL_TRADE_COST, -1)
                        == 2 + random.lastDraw + 3 * maxLevel,
                "The emerald price must follow vanilla's formula 2 + draw + 3 * level at the"
                        + " maximum level");
        final TradePriceRandom lootRandom =
                new TradePriceRandom(
                        sharpness.value().getMaxLevel() - sharpness.value().getMinLevel() + 1);
        final LootContext lootContext =
                new LootContext.Builder(
                                new LootParams.Builder(level)
                                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                                        .create(LootContextParamSets.CHEST))
                        .withOptionalRandomSource(lootRandom)
                        .create(java.util.Optional.empty());
        final ItemStack lootBook = function.apply(new ItemStack(Items.BOOK), lootContext);
        helper.assertTrue(
                enchantmentLevel(lootBook, DataComponents.STORED_ENCHANTMENTS, sharpness)
                        == sharpness.value().getMinLevel(),
                "Loot outside a villager trade must keep the level vanilla rolled, "
                        + sharpness.value().getMinLevel());
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean oldBooks = config.maxEnchantedBookTrades();
        try {
            config.setMaxEnchantedBookTrades(false);
            final ItemStack unmaxedBook = function.apply(new ItemStack(Items.BOOK), context);
            helper.assertTrue(
                    enchantmentLevel(unmaxedBook, DataComponents.STORED_ENCHANTMENTS, sharpness)
                            == sharpness.value().getMinLevel(),
                    "With the book setting off, a trade must keep the level vanilla rolled, "
                            + sharpness.value().getMinLevel());
        } finally {
            config.setMaxEnchantedBookTrades(oldBooks);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void generatedBookTradePricesUseTheMaxLevel(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final HolderSet<Enchantment> doubleTradePrice =
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(EnchantmentTags.DOUBLE_TRADE_PRICE);
        boolean foundBook = false;
        for (int i = 0; i < 20; i++) {
            final Villager villager =
                    createVillager(
                            helper,
                            level,
                            VillagerProfession.LIBRARIAN,
                            1,
                            1 + (i % 5),
                            2,
                            1 + (i / 5));
            for (MerchantOffer offer : villager.getOffers()) {
                final ItemEnchantments stored =
                        offer.getResult()
                                .getOrDefault(
                                        DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
                if (stored.isEmpty()) {
                    continue;
                }
                foundBook = true;
                for (Holder<Enchantment> enchantment : stored.keySet()) {
                    // EnchantRandomlyFunction.java:98 draws 2 + [0, 5 + level * 10) + 3 * level per
                    // enchantment, VillagerTrade.java:114-119 doubles it for the trade's
                    // double_trade_price enchantments, and TradeCost.toItemCost clamps the count to
                    // the item's stack size (TradeCost.java:34-37).
                    final int multiplier = doubleTradePrice.contains(enchantment) ? 2 : 1;
                    final int minimum =
                            Math.min(64, multiplier * (3 * enchantment.value().getMaxLevel() + 2));
                    helper.assertTrue(
                            offer.getBaseCostA().count() >= minimum,
                            "A generated enchanted book trade must cost at least "
                                    + minimum
                                    + " emeralds for "
                                    + enchantment.getRegisteredName()
                                    + " at its maximum level, but it costs "
                                    + offer.getBaseCostA().count());
                }
            }
        }
        helper.assertTrue(foundBook, "Expected at least one generated enchanted book trade");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void rerollsUntradedVillagersWithoutProtectedOffers(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.player();
            final var enchantmentRegistry =
                    level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            final Holder<Enchantment> mending =
                    enchantmentRegistry.wrapAsHolder(
                            enchantmentRegistry.getValueOrThrow(Enchantments.MENDING));
            final ItemStack mendingBook =
                    enchantedStack(
                            new ItemStack(Items.ENCHANTED_BOOK),
                            DataComponents.STORED_ENCHANTMENTS,
                            mending);
            final TradeFilter filter = TradeFilter.fromStack(mendingBook);
            final MerchantOffer protectedOffer =
                    new MerchantOffer(new ItemCost(Items.EMERALD), mendingBook, 1, 1, 0.0F);
            final MerchantOffers originalOffers = new MerchantOffers();
            originalOffers.add(protectedOffer);
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            villager.setOffers(originalOffers);

            final PlayerTradeFilters filters = PlayerTradeFilters.shared();
            filters.clear(player);
            filters.add(player, filter);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "A matching per-player filter must block the reroll");
            helper.assertTrue(
                    villager.getOffers().getFirst() == protectedOffer,
                    "A blocked reroll must preserve the existing offers");

            filters.clear(player);
            helper.assertTrue(
                    TradeRerollService.reroll(player, villager, false),
                    "An untraded novice villager without protected offers must reroll");
            helper.assertTrue(
                    !villager.getOffers().contains(protectedOffer),
                    "A successful reroll must replace the previous offers");

            originalOffers.clear();
            originalOffers.add(protectedOffer);
            villager.setOffers(originalOffers);
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
            helper.assertTrue(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "Sneak-right-clicking with an emerald must consume the interaction");
            helper.assertTrue(
                    !villager.getOffers().contains(protectedOffer),
                    "The emerald interaction must reroll eligible villager trades");
            player.setShiftKeyDown(false);

            protectedOffer.increaseUses();
            originalOffers.clear();
            originalOffers.add(protectedOffer);
            villager.setOffers(originalOffers);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "A villager with a used trade must be locked against rerolls");
            final Villager nitwit =
                    createVillager(helper, level, VillagerProfession.NITWIT, 1, 3, 2, 2);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, nitwit, false),
                    "Nitwits cannot acquire a profession and must not report a successful reroll");
            helper.assertTrue(
                    nitwit.getOffers().isEmpty(), "Rejected nitwits must keep their empty offers");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void rerollRecalculatesOpenMerchantResult(final GameTestHelper helper) {
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.player();
            final Villager villager =
                    createVillager(
                            helper, helper.getLevel(), VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            final MerchantOffers offers = new MerchantOffers();
            offers.add(
                    new MerchantOffer(
                            new ItemCost(Items.EMERALD),
                            java.util.Optional.of(new ItemCost(Items.BOOK)),
                            new ItemStack(Items.DIAMOND),
                            1,
                            1,
                            0));
            offers.add(
                    new MerchantOffer(
                            new ItemCost(Items.EMERALD),
                            java.util.Optional.of(new ItemCost(Items.BOOK)),
                            new ItemStack(Items.NETHER_STAR),
                            1,
                            1,
                            0));
            villager.setOffers(offers);
            villager.setTradingPlayer(player);
            final var previousMenu = player.containerMenu;
            final var menu =
                    new net.minecraft.world.inventory.MerchantMenu(
                            1, player.getInventory(), villager);
            player.containerMenu = menu;
            try {
                menu.getSlot(0).set(new ItemStack(Items.EMERALD, 64));
                menu.getSlot(1).set(new ItemStack(Items.BOOK, 3));
                menu.setSelectionHint(1);
                helper.assertTrue(
                        menu.getSlot(2).getItem().is(Items.NETHER_STAR),
                        "Old offer must initially have a result");
                helper.assertTrue(
                        TradeRerollService.reroll(player, villager, false),
                        "An open eligible merchant must reroll");
                helper.assertTrue(
                        !menu.getSlot(2).getItem().is(Items.NETHER_STAR),
                        "Old output must not remain collectible after reroll");
                helper.assertTrue(
                        menu.getSlot(0).getItem().getCount() == 64,
                        "Recalculation must preserve the first payment");
                helper.assertTrue(
                        menu.getSlot(1).getItem().is(Items.BOOK)
                                && menu.getSlot(1).getItem().getCount() == 3,
                        "Recalculation must preserve the second payment");
                // Equal-cost offers expose the retained selection without depending on randomized
                // reroll outputs.
                final MerchantOffers selectionProbe = new MerchantOffers();
                selectionProbe.add(
                        new MerchantOffer(
                                new ItemCost(Items.EMERALD),
                                java.util.Optional.of(new ItemCost(Items.BOOK)),
                                new ItemStack(Items.DIAMOND),
                                1,
                                1,
                                0));
                selectionProbe.add(
                        new MerchantOffer(
                                new ItemCost(Items.EMERALD),
                                java.util.Optional.of(new ItemCost(Items.BOOK)),
                                new ItemStack(Items.GOLD_INGOT),
                                1,
                                1,
                                0));
                villager.setOffers(selectionProbe);
                menu.getSlot(0).setChanged();
                helper.assertTrue(
                        menu.getSlot(2).getItem().is(Items.GOLD_INGOT),
                        "Reroll must retain offer 1 so the server stays aligned with the displayed client selection");
            } finally {
                player.containerMenu = previousMenu;
                villager.setTradingPlayer(null);
            }
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void defaultsProtectOnlyBooksAtTheHighestLevel(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        final Holder<Enchantment> knockback = enchantments.getOrThrow(Enchantments.KNOCKBACK);
        final int highest = sharpness.value().getMaxLevel();
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper);
                GameTestPlayer otherFixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.player();
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);

            villager.setOffers(bookOffer(sharpness, highest - 1));
            helper.assertTrue(
                    TradeRerollService.reroll(player, villager, false),
                    "A lower level must not block a reroll");
            villager.setOffers(bookOffer(knockback, knockback.value().getMaxLevel()));
            helper.assertTrue(
                    TradeRerollService.reroll(player, villager, false),
                    "An enchantment outside the list must not block a reroll");
            villager.setOffers(
                    offerOf(
                            enchantedStack(
                                    new ItemStack(Items.DIAMOND_SWORD),
                                    DataComponents.ENCHANTMENTS,
                                    sharpness,
                                    highest)));
            helper.assertTrue(
                    TradeRerollService.reroll(player, villager, false),
                    "Enchanted gear must not block a reroll");

            villager.setOffers(bookOffer(sharpness, highest + 1));
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "A level above the highest must block a reroll too");
            villager.setOffers(bookOffer(sharpness, highest));
            helper.assertTrue(
                    deniedWith(fixture, villager, "smarttrades.reroll.protected"),
                    "A default at its highest level must block a reroll");
            final String link =
                    fixture.messages().stream()
                            .flatMap(message -> message.toFlatList().stream())
                            .map(part -> part.getStyle().getClickEvent())
                            .filter(ClickEvent.RunCommand.class::isInstance)
                            .map(click -> ((ClickEvent.RunCommand) click).command())
                            .findFirst()
                            .orElse("");
            helper.assertValueEqual(
                    link,
                    "/smarttrades filter remove minecraft:enchanted_book minecraft:sharpness",
                    "the link that lifts the protection");
            helper.assertTrue(
                    command(player, link.substring("/smarttrades ".length())) == 1,
                    "The link must remove the default");
            helper.assertTrue(
                    TradeRerollService.reroll(player, villager, false),
                    "A removed default must not block a reroll");

            villager.setOffers(bookOffer(sharpness, highest));
            helper.assertTrue(
                    deniedWith(otherFixture, villager, "smarttrades.reroll.protected"),
                    "One player's removal must not change another player's defaults");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void theFirstTradeOrRerollIntroducesTheDefaultsOnce(final GameTestHelper helper) {
        try (GameTestPlayer trader = GameTestPlayer.mock(helper);
                GameTestPlayer reroller = GameTestPlayer.mock(helper)) {
            final Villager villager =
                    createVillager(
                            helper, helper.getLevel(), VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            villager.setOffers(paperOffer());
            trader.clearMessages();
            final SmartTradesConfig config = SmartTradesConfigManager.config();
            final List<String> configured = config.defaultProtectedEnchantments();
            config.setDefaultProtectedEnchantments(List.of());
            try {
                villager.interact(trader.player(), InteractionHand.MAIN_HAND, villager.position());
            } finally {
                config.setDefaultProtectedEnchantments(configured);
            }
            helper.assertTrue(
                    !toldWith(trader, "smarttrades.intro"),
                    "Without defaults there is nothing to introduce yet");
            villager.setTradingPlayer(null);
            villager.interact(trader.player(), InteractionHand.MAIN_HAND, villager.position());
            helper.assertTrue(
                    toldWith(trader, "smarttrades.intro"),
                    "The first trade with defaults must introduce them");
            helper.assertTrue(
                    trader.messages().stream()
                            .anyMatch(message -> message.getString().startsWith("Mending, ")),
                    "The introduction must name the enchantments");
            villager.setTradingPlayer(null);
            trader.clearMessages();
            villager.interact(trader.player(), InteractionHand.MAIN_HAND, villager.position());
            helper.assertTrue(
                    !toldWith(trader, "smarttrades.intro"), "The introduction must come only once");
            villager.setTradingPlayer(null);

            final ServerPlayer player = reroller.player();
            final PlayerTradeFilters filters = PlayerTradeFilters.shared();
            filters.clear(player);
            filters.add(player, TradeFilter.fromStack(new ItemStack(Items.BOOK)));
            reroller.clearMessages();
            villager.interact(player, InteractionHand.MAIN_HAND, villager.position());
            helper.assertTrue(
                    !toldWith(reroller, "smarttrades.intro"),
                    "A player who dropped the defaults needs no introduction to them");
            villager.setTradingPlayer(null);

            config.setDefaultProtectedEnchantments(List.of("minecraft:knockback"));
            reroller.clearMessages();
            try {
                TradeRerollService.reroll(player, villager, false);
            } finally {
                config.setDefaultProtectedEnchantments(configured);
            }
            helper.assertTrue(
                    toldWith(reroller, "smarttrades.intro"),
                    "The first reroll with an applicable default must introduce it");
        }
        helper.succeed();
    }

    private static MerchantOffers bookOffer(
            final Holder<Enchantment> enchantment, final int enchantmentLevel) {
        return offerOf(
                enchantedStack(
                        new ItemStack(Items.ENCHANTED_BOOK),
                        DataComponents.STORED_ENCHANTMENTS,
                        enchantment,
                        enchantmentLevel));
    }

    private static MerchantOffers offerOf(final ItemStack result) {
        final MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), result, 1, 1, 0));
        return offers;
    }

    @ServerGameTest(maxTicks = 40)
    public static void filterCommandsValidateAndIsolatePlayers(final GameTestHelper helper) {
        try (GameTestPlayer playerFixture = GameTestPlayer.mock(helper);
                GameTestPlayer otherFixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = playerFixture.player();
            final ServerPlayer other = otherFixture.player();
            final PlayerTradeFilters filters = PlayerTradeFilters.shared();
            try {
                final SmartTradesConfig config = SmartTradesConfigManager.config();
                final List<String> configured = config.defaultProtectedEnchantments();
                config.setDefaultProtectedEnchantments(List.of("smarttrades:missing"));
                try {
                    helper.assertTrue(
                            command(player, "filter list") == 0,
                            "An enchantment that does not exist must not be listed");
                    helper.assertTrue(
                            command(player, "filter clear") == 0,
                            "Clearing must agree with an empty list");
                } finally {
                    config.setDefaultProtectedEnchantments(configured);
                }
                final int defaults = filters.defaults(player).size();
                helper.assertTrue(defaults == 15, "Every player starts with 15 protections");
                helper.assertTrue(
                        command(player, "filter list") == defaults,
                        "The list must report the default protections");
                filters.clear(player);
                helper.assertTrue(
                        command(player, "filter list") == 0, "Clearing drops the defaults too");
                helper.assertTrue(
                        filters.defaults(other).size() == defaults,
                        "Clearing must not change another player's defaults");
                helper.assertTrue(
                        command(player, "filter add minecraft:enchanted_book minecraft:mending")
                                == 1,
                        "Add must succeed");
                helper.assertTrue(
                        command(player, "filter add minecraft:enchanted_book minecraft:mending")
                                == 0,
                        "Duplicates must not be added");
                helper.assertTrue(
                        command(player, "filter list") == 1,
                        "List must report the stored filter count");
                helper.assertTrue(
                        filters.get(other).isEmpty(),
                        "Commands must not change another player's filters");
                helper.assertTrue(
                        command(player, "filter add smarttrades:missing") == 0,
                        "Unknown items must be rejected");
                helper.assertTrue(
                        command(player, "filter add minecraft:book smarttrades:missing") == 0,
                        "Unknown enchantments must be rejected");
                helper.assertTrue(
                        filters.get(player).size() == 1, "Invalid arguments must not add filters");
                helper.assertTrue(
                        command(player, "filter remove minecraft:book") == 0,
                        "Removing a missing filter must report no change");
                helper.assertTrue(
                        command(player, "filter toggle minecraft:book") == 1, "Toggle must add");
                helper.assertTrue(filters.get(player).size() == 2, "Toggled filter must be stored");
                helper.assertTrue(
                        command(player, "filter toggle minecraft:book") == 1, "Toggle must remove");
                helper.assertTrue(
                        command(player, "filter remove minecraft:enchanted_book minecraft:mending")
                                == 1,
                        "Remove must succeed");
                helper.assertTrue(
                        command(player, "filter clear") == 0,
                        "Clearing empty filters must report no change");
                command(player, "filter add minecraft:book");
                helper.assertTrue(
                        command(player, "filter clear") == 1, "Clear must remove stored filters");
                helper.assertTrue(
                        command(player, "reroll") == 0, "Reroll requires an open trading session");
            } finally {
                filters.clear(player);
                filters.clear(other);
            }
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void rejectsIneligibleVillagersAndPreservesEmeralds(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        try (GameTestPlayer playerFixture = GameTestPlayer.mock(helper);
                GameTestPlayer otherFixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = playerFixture.player();
            final ServerPlayer other = otherFixture.player();
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            final MerchantOffers offers = new MerchantOffers();
            offers.add(
                    new MerchantOffer(
                            new ItemCost(Items.EMERALD), new ItemStack(Items.PAPER), 1, 1, 0));
            villager.setOffers(offers);
            villager.setBaby(true);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false), "Babies must be rejected");
            villager.setBaby(false);
            villager.setVillagerData(
                    villager.getVillagerData()
                            .withProfession(level.registryAccess(), VillagerProfession.NONE));
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "Unemployed villagers must be rejected");
            villager.setVillagerData(
                    villager.getVillagerData()
                            .withProfession(level.registryAccess(), VillagerProfession.LIBRARIAN)
                            .withLevel(2));
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "Non-novices must be rejected");
            villager.setVillagerData(villager.getVillagerData().withLevel(1));
            villager.setOffers(offers);
            villager.setVillagerXp(1);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "Experienced novices must be rejected");
            villager.setVillagerXp(0);
            villager.setTradingPlayer(other);
            helper.assertTrue(
                    !TradeRerollService.reroll(player, villager, false),
                    "Another player's merchant must be protected");
            villager.setTradingPlayer(null);
            helper.assertTrue(
                    villager.getOffers() == offers, "Rejected rerolls must preserve offers");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD, 3));
            helper.assertTrue(
                    !TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "Standing interactions must pass through");
            player.setShiftKeyDown(true);
            helper.assertTrue(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "Emerald reroll must be handled");
            helper.assertTrue(
                    player.getMainHandItem().getCount() == 3, "Reroll must not consume emeralds");
            helper.assertTrue(
                    villager.getOffers() != offers
                            || !offers.getFirst().getResult().is(Items.PAPER),
                    "Eligible interaction must replace offers");
            player.setShiftKeyDown(false);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void spectatorsCannotReroll(final GameTestHelper helper) {
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper, GameType.SPECTATOR)) {
            final ServerPlayer player = fixture.player();
            final Villager villager =
                    createVillager(
                            helper, helper.getLevel(), VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            villager.setOffers(paperOffer());
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
            helper.assertFalse(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "Spectator interactions must pass through, as vanilla's Player.interactOn does");
            helper.assertTrue(offersPaper(villager), "Spectators must not reroll");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void offHandEmeraldsPassThrough(final GameTestHelper helper) {
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.player();
            final Villager villager =
                    createVillager(
                            helper, helper.getLevel(), VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            villager.setOffers(paperOffer());
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.EMERALD));
            helper.assertFalse(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "An empty main hand must pass through even with an off-hand emerald");
            helper.assertFalse(
                    TradeRerollService.interact(player, villager, InteractionHand.OFF_HAND)
                            .consumesAction(),
                    "Off-hand emerald interactions must pass through to vanilla");
            helper.assertTrue(offersPaper(villager), "Off-hand emeralds must not reroll");
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void professionsWithoutNoviceTradesAreRejected(final GameTestHelper helper) {
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final Villager villager =
                    createVillager(
                            helper, helper.getLevel(), VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            final VillagerData librarian = villager.getVillagerData();
            // Restored before the tick ends: VillagerData.STREAM_CODEC sends the profession as a
            // registry id (VillagerData.java:39), which these unregistered holders do not have.
            try {
                villager.setVillagerData(
                        librarian.withProfession(
                                unregisteredProfession(
                                        helper, "tradeless", Int2ObjectMaps.emptyMap())));
                helper.assertTrue(
                        deniedWith(fixture, villager, "smarttrades.reroll.no_profession"),
                        "Professions without novice trades must be rejected");

                final Int2ObjectMap<ResourceKey<TradeSet>> noviceAndMaster =
                        Int2ObjectMap.ofEntries(
                                Int2ObjectMap.entry(
                                        VillagerData.MIN_VILLAGER_LEVEL,
                                        TradeSets.WEAPONSMITH_LEVEL_1),
                                Int2ObjectMap.entry(
                                        VillagerData.MAX_VILLAGER_LEVEL,
                                        TradeSets.WEAPONSMITH_LEVEL_5));
                villager.setVillagerData(
                        librarian
                                .withProfession(
                                        unregisteredProfession(
                                                helper, "novice_and_master", noviceAndMaster))
                                .withLevel(3));
                helper.assertTrue(
                        deniedWith(fixture, villager, "smarttrades.reroll.experienced"),
                        "A villager above novice must be told it is not a novice, also at a"
                                + " level its profession has no trades for");
            } finally {
                villager.setVillagerData(librarian);
            }
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void filtersMatchBothEnchantmentComponents(final GameTestHelper helper) {
        final var registry =
                helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> mending = registry.getOrThrow(Enchantments.MENDING);
        final Holder<Enchantment> sharpness = registry.getOrThrow(Enchantments.SHARPNESS);
        final ItemStack book =
                enchantedStack(
                        new ItemStack(Items.ENCHANTED_BOOK),
                        DataComponents.STORED_ENCHANTMENTS,
                        mending);
        final ItemStack sword =
                enchantedStack(
                        new ItemStack(Items.DIAMOND_SWORD), DataComponents.ENCHANTMENTS, mending);
        final TradeFilter bookFilter = TradeFilter.fromStack(book);
        final TradeFilter swordFilter = TradeFilter.fromStack(sword);
        helper.assertTrue(bookFilter.matches(book), "Stored enchantments must match");
        helper.assertTrue(swordFilter.matches(sword), "Regular enchantments must match");
        helper.assertTrue(
                !bookFilter.matches(sword), "An enchantment filter must also match the item");
        helper.assertTrue(
                !swordFilter.matches(
                        enchantedStack(
                                new ItemStack(Items.DIAMOND_SWORD),
                                DataComponents.ENCHANTMENTS,
                                sharpness)),
                "Different enchantments must not match");
        helper.assertTrue(
                !swordFilter.matches(new ItemStack(Items.DIAMOND_SWORD)),
                "Missing enchantments must not match");
        final TradeFilter allSwords =
                new TradeFilter(swordFilter.item(), java.util.Optional.empty());
        helper.assertTrue(
                allSwords.matches(new ItemStack(Items.DIAMOND_SWORD)),
                "Item-only filters must match unenchanted outputs");
        helper.assertTrue(
                allSwords.matches(sword), "Item-only filters must also match enchanted outputs");
        helper.assertTrue(
                swordFilter
                        .description(helper.getLevel().registryAccess())
                        .getString()
                        .equals("Diamond Sword (Mending)"),
                "Messages must show names, not IDs");
        final Identifier removed = Identifier.fromNamespaceAndPath("removedmod", "gone");
        helper.assertValueEqual(
                new TradeFilter(removed, swordFilter.enchantment())
                        .description(helper.getLevel().registryAccess())
                        .getString(),
                "removedmod:gone (Mending)",
                "a filter for a removed item");
        helper.assertValueEqual(
                new TradeFilter(swordFilter.item(), java.util.Optional.of(removed))
                        .description(helper.getLevel().registryAccess())
                        .getString(),
                "Diamond Sword (removedmod:gone)",
                "a filter for a removed enchantment");
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void configSettingsControlOnlyNewOffers(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean oldBooks = config.maxEnchantedBookTrades();
        final boolean oldItems = config.maxEnchantedItemTrades();
        final Holder<Enchantment> sharpness =
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS);
        final Villager villager =
                createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
        try {
            for (boolean books : new boolean[] {false, true}) {
                for (boolean items : new boolean[] {false, true}) {
                    config.setMaxEnchantedBookTrades(books);
                    config.setMaxEnchantedItemTrades(items);
                    final MerchantOffers offers = new MerchantOffers();
                    offers.add(
                            new MerchantOffer(
                                    new ItemCost(Items.EMERALD),
                                    enchantedStack(
                                            new ItemStack(Items.ENCHANTED_BOOK),
                                            DataComponents.STORED_ENCHANTMENTS,
                                            sharpness),
                                    1,
                                    1,
                                    0));
                    offers.add(
                            new MerchantOffer(
                                    new ItemCost(Items.EMERALD),
                                    enchantedStack(
                                            new ItemStack(Items.ENCHANTED_BOOK),
                                            DataComponents.STORED_ENCHANTMENTS,
                                            sharpness),
                                    1,
                                    1,
                                    0));
                    offers.add(
                            new MerchantOffer(
                                    new ItemCost(Items.EMERALD),
                                    enchantedStack(
                                            new ItemStack(Items.DIAMOND_SWORD),
                                            DataComponents.ENCHANTMENTS,
                                            sharpness),
                                    1,
                                    1,
                                    0));
                    villager.setOffers(offers);
                    SmartTrades.maximizeNewVillagerOffers(villager, 1);
                    helper.assertTrue(
                            enchantmentLevel(
                                            offers.get(0),
                                            DataComponents.STORED_ENCHANTMENTS,
                                            sharpness)
                                    == 1,
                            "Previously generated offers must be untouched");
                    helper.assertTrue(
                            enchantmentLevel(
                                            offers.get(1),
                                            DataComponents.STORED_ENCHANTMENTS,
                                            sharpness)
                                    == (books ? 5 : 1),
                            "The book setting must control new outputs");
                    helper.assertTrue(
                            enchantmentLevel(offers.get(2), DataComponents.ENCHANTMENTS, sharpness)
                                    == (items ? 5 : 1),
                            "The item setting must control new outputs");
                }
            }
        } finally {
            config.setMaxEnchantedBookTrades(oldBooks);
            config.setMaxEnchantedItemTrades(oldItems);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void levelUpMaximizesOnlyTheNewOffers(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean oldBooks = config.maxEnchantedBookTrades();
        final boolean oldItems = config.maxEnchantedItemTrades();
        final Holder<Enchantment> sharpness =
                level.registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS);
        try {
            config.setMaxEnchantedBookTrades(true);
            config.setMaxEnchantedItemTrades(true);
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.WEAPONSMITH, 4, 2, 2, 2);
            final MerchantOffer oldOffer =
                    new MerchantOffer(
                            new ItemCost(Items.EMERALD),
                            enchantedStack(
                                    new ItemStack(Items.DIAMOND_SWORD),
                                    DataComponents.ENCHANTMENTS,
                                    sharpness),
                            1,
                            VillagerData.getMaxXpPerLevel(4),
                            0.0F);
            final MerchantOffers offers = new MerchantOffers();
            offers.add(oldOffer);
            villager.setOffers(offers);

            villager.notifyTrade(oldOffer);

            helper.assertTrue(
                    villager.getVillagerData().level() == 5,
                    "Trading the offer must level the weaponsmith up to master");
            helper.assertTrue(
                    enchantmentLevel(oldOffer, DataComponents.ENCHANTMENTS, sharpness) == 1,
                    "Offers from before the level-up must keep their enchantment levels");
            boolean foundNewEnchantedOffer = false;
            for (int i = 1; i < offers.size(); i++) {
                final ItemEnchantments enchantments =
                        offers.get(i)
                                .getResult()
                                .getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
                for (Holder<Enchantment> enchantment : enchantments.keySet()) {
                    foundNewEnchantedOffer = true;
                    helper.assertTrue(
                            enchantments.getLevel(enchantment) == enchantment.value().getMaxLevel(),
                            "Offers added by the level-up must be at maximum level");
                }
            }
            helper.assertTrue(
                    foundNewEnchantedOffer,
                    "The master weaponsmith level-up must add an enchanted offer");
        } finally {
            config.setMaxEnchantedBookTrades(oldBooks);
            config.setMaxEnchantedItemTrades(oldItems);
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void rerollCommandReachesTheWholeTradingRange(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper, GameType.SURVIVAL)) {
            final ServerPlayer player = fixture.moveTo(helper, new BlockPos(1, 1, 1)).player();
            player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE).setBaseValue(6.0);
            final double tradingRange =
                    player.entityInteractionRange() + Container.DEFAULT_DISTANCE_BUFFER;

            final Villager beyondRange =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            try {
                beyondRange.snapTo(
                        player.getX(), player.getEyeY() + tradingRange + 0.1, player.getZ());
                beyondRange.setTradingPlayer(player);
                helper.assertFalse(
                        beyondRange.stillValid(player),
                        "The far villager must be outside vanilla's trading range");
                helper.assertTrue(
                        TradeRerollService.rerollTradingVillager(player) == 0,
                        "The command must not reach a villager whose trading screen vanilla closes");
            } finally {
                beyondRange.discard();
            }

            final Villager withinRange =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            try {
                withinRange.snapTo(player.getX(), player.getY() + 10.0, player.getZ());
                withinRange.setOffers(paperOffer());
                withinRange.setTradingPlayer(player);
                helper.assertTrue(
                        withinRange.stillValid(player),
                        "The near villager must be inside vanilla's trading range");
                helper.assertFalse(
                        player.getBoundingBox()
                                .inflate(8.0)
                                .intersects(withinRange.getBoundingBox()),
                        "The near villager must be more than 8 blocks away");
                helper.assertTrue(
                        TradeRerollService.rerollTradingVillager(player) == 1,
                        "The command must reach a trading villager anywhere in the trading range");
            } finally {
                withinRange.discard();
            }
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void rerollCooldownSpacesRepeatedRerolls(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final GameTestPlayer fixture = GameTestPlayer.mock(helper);
        boolean closedLater = false;
        try {
            final ServerPlayer player = fixture.moveTo(helper, new BlockPos(1, 1, 2)).player();
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 2, 2);
            villager.setOffers(paperOffer());
            helper.assertTrue(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "The first reroll gesture must be handled");
            helper.assertFalse(
                    offersPaper(villager), "The first reroll gesture must reroll the villager");

            villager.setOffers(paperOffer());
            helper.assertTrue(
                    TradeRerollService.interact(player, villager, InteractionHand.MAIN_HAND)
                            .consumesAction(),
                    "A gesture during the cooldown must be handled");
            helper.assertTrue(
                    offersPaper(villager), "A gesture during the cooldown must not reroll");
            helper.assertTrue(
                    villager.getTradingPlayer() == null,
                    "A gesture during the cooldown must not open trading");
            villager.setTradingPlayer(player);
            helper.assertTrue(
                    villager.stillValid(player), "The command must be able to see the villager");
            helper.assertTrue(
                    TradeRerollService.rerollTradingVillager(player) == 0,
                    "The command during the cooldown must not reroll");
            fixture.clearMessages();
            configCommand(helper, player.createCommandSourceStack(), "reroll");
            helper.assertTrue(
                    fixture.clicks() == 0 && fixture.messages().isEmpty(),
                    "The command during the cooldown must be silent");
            villager.setTradingPlayer(null);
            helper.assertTrue(
                    offersPaper(villager), "The command during the cooldown must keep the offers");

            helper.runAfterDelay(
                    TradeRerollService.REROLL_COOLDOWN_TICKS,
                    () -> {
                        try {
                            helper.assertTrue(
                                    TradeRerollService.interact(
                                                    player, villager, InteractionHand.MAIN_HAND)
                                            .consumesAction(),
                                    "The gesture after the cooldown must be handled");
                            helper.assertFalse(
                                    offersPaper(villager),
                                    "The gesture after the cooldown must reroll again");
                        } finally {
                            fixture.close();
                        }
                        helper.succeed();
                    });
            closedLater = true;
        } finally {
            if (!closedLater) {
                fixture.close();
            }
        }
    }

    @ServerGameTest(maxTicks = 40)
    public static void sneakClickWithAnEmeraldNeverOpensTrading(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper);
                GameTestPlayer otherFixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player =
                    fixture.moveTo(helper, new BlockPos(1, 1, 2)).markLoaded().player();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
            PlayerTradeFilters.shared().clear(player);
            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            villager.setOffers(paperOffer());

            assertSneakClickSays(helper, fixture, villager, "New trades:");
            assertSneakClickSays(helper, fixture, villager, "");

            // Each villager from here on is another one, so no refusal hides the next.
            final Villager experienced =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 2, 2, 1, 2);
            experienced.setOffers(paperOffer());
            final Villager used =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            used.setOffers(paperOffer());
            used.getOffers().getFirst().increaseUses();
            final Villager baby =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            baby.setBaby(true);
            final Villager nitwit =
                    createVillager(helper, level, VillagerProfession.NITWIT, 1, 2, 1, 2);
            final Villager unemployed =
                    createVillager(helper, level, VillagerProfession.NONE, 1, 2, 1, 2);
            final Villager busy =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            busy.setTradingPlayer(otherFixture.player());
            final Villager kept =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            final Holder<Enchantment> mending =
                    level.registryAccess()
                            .lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.MENDING);
            kept.setOffers(bookOffer(mending, 1));
            final Villager keptItem =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            keptItem.setOffers(paperOffer());

            final PlayerTradeFilters filters = PlayerTradeFilters.shared();
            try (GameTestPlayer fresh = GameTestPlayer.mock(helper)) {
                final ServerPlayer clicker =
                        fresh.moveTo(helper, new BlockPos(1, 1, 2)).markLoaded().player();
                clicker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
                clicker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BOOK));
                filters.introduce(clicker.getUUID());
                filters.add(clicker, TradeFilter.fromStack(new ItemStack(Items.PAPER)));
                assertSneakClickSays(
                        helper,
                        fresh,
                        experienced,
                        "Not rerolled: this villager has traded before.");
                assertSneakClickSays(
                        helper, fresh, used, "Not rerolled: a trade was already used.");
                assertSneakClickSays(
                        helper, fresh, baby, "Not rerolled: baby villagers have no trades.");
                for (final Villager jobless : List.of(nitwit, unemployed)) {
                    assertSneakClickSays(
                            helper, fresh, jobless, "Not rerolled: this villager has no trades.");
                }
                assertSneakClickSays(
                        helper, fresh, busy, "Not rerolled: someone else is trading here.");
                helper.assertTrue(
                        busy.getTradingPlayer() == otherFixture.player(),
                        "The other player must keep the villager");
                final String link = "\n[Take it off the list]";
                assertSneakClickSays(
                        helper, fresh, kept, "Not rerolled: Mending is on your keep list." + link);
                assertSneakClickSays(
                        helper,
                        fresh,
                        keptItem,
                        "Not rerolled: Paper is on your keep list." + link);
                helper.assertTrue(offersPaper(keptItem), "A refused click must keep the offers");
                assertSneakClickSays(helper, fresh, keptItem, "");
                filters.clear(clicker);
                clicker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                clicker.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                interact(fresh, experienced, InteractionHand.MAIN_HAND, false);
                helper.assertTrue(
                        clicker.containerMenu instanceof MerchantMenu,
                        "A plain right-click must still open the trades");
                clicker.closeContainer();
            }
        }
        helper.succeed();
    }

    /** Clicks with both hands, as a client does whose main hand did nothing. */
    private static void assertSneakClickSays(
            final GameTestHelper helper,
            final GameTestPlayer fixture,
            final Villager villager,
            final String answer) {
        fixture.clearMessages();
        interact(fixture, villager, InteractionHand.MAIN_HAND, true);
        interact(fixture, villager, InteractionHand.OFF_HAND, true);
        final String said = String.join("\n", fixture.messageTexts());
        helper.assertTrue(
                answer.isEmpty()
                        ? said.isEmpty()
                        : answer.equals("New trades:")
                                ? said.startsWith("[SmartTrades] " + answer)
                                : said.equals("[SmartTrades] " + answer),
                "Expected the answer '" + answer + "', got: " + said);
        helper.assertValueEqual(
                CommandAnswers.unsharedLines(fixture.messages()),
                List.of(),
                "lines in odd colours");
        helper.assertFalse(
                fixture.player().containerMenu instanceof MerchantMenu,
                "A sneak-click with an emerald opened the trades: " + answer);
        helper.assertFalse(
                villager.getTradingPlayer() == fixture.player(),
                "A sneak-click with an emerald started trading: " + answer);
    }

    /** Without what the game tells every player, such as who joins another test. */
    private static long answers(final GameTestPlayer fixture) {
        return fixture.messageTexts().stream()
                .filter(text -> text.startsWith("[SmartTrades] "))
                .count();
    }

    /** Sends the packet of a right-click, so that each loader's own event answers it. */
    private static void interact(
            final GameTestPlayer fixture,
            final Villager villager,
            final InteractionHand hand,
            final boolean sneaking) {
        fixture.player()
                .connection
                .handleInteract(
                        new ServerboundInteractPacket(villager.getId(), hand, Vec3.ZERO, sneaking));
    }

    @ServerGameTest(maxTicks = 60)
    public static void aHeldKeyHearsARefusalOnce(final GameTestHelper helper) {
        final GameTestPlayer fixture = GameTestPlayer.mock(helper);
        final ServerPlayer player =
                fixture.moveTo(helper, new BlockPos(1, 1, 2)).markLoaded().player();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.EMERALD));
        final Villager nitwit =
                createVillager(helper, helper.getLevel(), VillagerProfession.NITWIT, 1, 2, 1, 2);
        fixture.clearMessages();
        // The game repeats a held right-click every 4 ticks.
        final int repeat = 4;
        final int clicks = 5;
        for (int click = 0; click < clicks; click++) {
            helper.runAtTickTime(
                    1 + click * repeat,
                    () -> interact(fixture, nitwit, InteractionHand.MAIN_HAND, true));
        }
        final int released = 1 + clicks * repeat;
        helper.runAtTickTime(
                released,
                () -> helper.assertValueEqual(answers(fixture), 1L, "answers to one held key"));
        helper.runAtTickTime(
                released + TradeRerollService.REROLL_COOLDOWN_TICKS,
                () -> {
                    try (fixture) {
                        interact(fixture, nitwit, InteractionHand.MAIN_HAND, true);
                        helper.assertValueEqual(
                                answers(fixture), 2L, "answers after another click");
                    }
                    helper.succeed();
                });
    }

    @ServerGameTest(maxTicks = 40)
    public static void aRerollSaysWhatEachTradeWasAndIs(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> thorns = enchantments.getOrThrow(Enchantments.THORNS);
        final ItemStack sword =
                enchantedStack(
                        new ItemStack(Items.IRON_SWORD),
                        DataComponents.ENCHANTMENTS,
                        enchantments.getOrThrow(Enchantments.UNBREAKING),
                        3);
        sword.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 5);
        final MerchantOffer buys =
                new MerchantOffer(
                        new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD), 1, 1, 0);
        final MerchantOffer sellsBook =
                new MerchantOffer(
                        new ItemCost(Items.EMERALD, 20),
                        java.util.Optional.of(new ItemCost(Items.BOOK)),
                        bookOffer(thorns, 3).getFirst().getResult(),
                        1,
                        1,
                        0);
        final MerchantOffer sellsSword =
                new MerchantOffer(new ItemCost(Items.EMERALD, 47), sword, 1, 1, 0);
        final MerchantOffer swaps =
                new MerchantOffer(
                        new ItemCost(Items.EMERALD),
                        java.util.Optional.of(new ItemCost(Items.GRAVEL, 10)),
                        new ItemStack(Items.FLINT, 10),
                        1,
                        1,
                        0);
        final List<String> texts =
                List.of(
                        "1 Emerald for 24 Paper",
                        "Thorns III Book for 20 Emeralds",
                        "Sharpness V +1 Iron Sword for 47 Emeralds",
                        "10 Flint for 1 Emerald + 10 Gravel");
        final List<MerchantOffer> trades = List.of(buys, sellsBook, sellsSword, swaps);
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.moveTo(helper, new BlockPos(1, 1, 2)).player();
            PlayerTradeFilters.shared().clear(player);
            for (int count = 0; count <= trades.size(); count++) {
                final Villager villager =
                        createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
                final MerchantOffers offers = new MerchantOffers();
                offers.addAll(trades.subList(0, count));
                villager.setOffers(offers);
                fixture.clearMessages();
                helper.assertTrue(
                        TradeRerollService.reroll(player, villager, true), "It must reroll");
                final List<String> lines = fixture.messageTexts();
                final List<MerchantOffer> now = villager.getOffers();
                helper.assertValueEqual(
                        lines.getFirst(), "[SmartTrades] New trades:", "the first line");
                helper.assertValueEqual(
                        lines.size(), 1 + Math.max(count, now.size()), "one row for each trade");
                for (int trade = 0; trade < lines.size() - 1; trade++) {
                    final String row = lines.get(trade + 1);
                    if (trade >= count) {
                        helper.assertTrue(
                                row.matches("New trade! .+ for .+"),
                                "A trade that replaces nothing is a new one: " + row);
                    } else if (trade >= now.size()) {
                        helper.assertValueEqual(row, "Gone: " + texts.get(trade), "a lost trade");
                    } else {
                        // The new side stands below when both do not fit one line.
                        final String[] sides = row.split("[ \n]\u2192 ", -1);
                        helper.assertValueEqual(sides.length, 2, "the sides of " + row);
                        helper.assertTrue(
                                row.contains("\n") || row.length() <= 53,
                                "The chat would wrap this line: " + row);
                        helper.assertValueEqual(sides[0], texts.get(trade), "what it was");
                        helper.assertTrue(
                                sides[1].matches(".*Emerald.* for .+|.+ for .*Emerald.*"),
                                "What it is now must have its price: " + row);
                    }
                }
                helper.assertValueEqual(
                        CommandAnswers.unsharedLines(fixture.messages()),
                        List.of(),
                        "lines in odd colours");
                helper.assertValueEqual(fixture.clicks(), 0, "clicks without a command");
                villager.discard();
            }

            final Villager villager =
                    createVillager(helper, level, VillagerProfession.LIBRARIAN, 1, 2, 1, 2);
            villager.setTradingPlayer(player);
            fixture.clearMessages();
            helper.assertTrue(command(player, "reroll") == 1, "The button's command must reroll");
            helper.assertTrue(
                    fixture.messageTexts().size() > 1
                            && fixture.messageTexts().getFirst().endsWith("New trades:"),
                    "The button must give the same answer: " + fixture.messageTexts());
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void raisedItemsCanCostTheirEnchantingLevel(final GameTestHelper helper) {
        final ServerLevel level = helper.getLevel();
        final var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final Holder<Enchantment> sharpness = enchantments.getOrThrow(Enchantments.SHARPNESS);
        final Holder<Enchantment> silkTouch = enchantments.getOrThrow(Enchantments.SILK_TOUCH);
        final int needed = sharpness.value().getMinCost(sharpness.value().getMaxLevel());
        final int rolled = 10;
        final Villager smith =
                createVillager(helper, level, VillagerProfession.WEAPONSMITH, 1, 2, 1, 2);
        final var trader = helper.spawn(EntityTypes.WANDERING_TRADER, 1, 1, 1);
        final CommandSourceStack operator = level.getServer().createCommandSourceStack();
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean oldItems = config.maxEnchantedItemTrades();
        final boolean oldPrices = config.raiseEnchantedItemPrices();
        try {
            config.setRaiseEnchantedItemPrices(false);
            helper.assertValueEqual(
                    itemCost(level, smith, Items.DIAMOND_SWORD, sharpness, rolled),
                    rolled,
                    "the price with the setting off");
            configCommand(helper, operator, "config raise_enchanted_item_prices enable");
            helper.assertValueEqual(
                    itemCost(level, smith, Items.DIAMOND_SWORD, sharpness, rolled),
                    needed,
                    "the price of a raised enchantment");
            helper.assertValueEqual(
                    itemCost(level, smith, Items.DIAMOND_PICKAXE, silkTouch, 19),
                    19,
                    "the price of an enchantment that was at its maximum already");
            helper.assertValueEqual(
                    itemCost(level, trader, Items.DIAMOND_SWORD, sharpness, rolled),
                    rolled,
                    "a wandering trader's price, whose items are not raised");
            config.setMaxEnchantedItemTrades(false);
            helper.assertValueEqual(
                    itemCost(level, smith, Items.DIAMOND_SWORD, sharpness, rolled),
                    rolled,
                    "the price of an item that is not raised");
            config.setMaxEnchantedItemTrades(true);

            int swords = 0;
            final int swordPrice = 8;
            for (int i = 0; i < 80; i++) {
                final Villager master =
                        createVillager(helper, level, VillagerProfession.WEAPONSMITH, 5, 2, 1, 2);
                for (final MerchantOffer offer : master.getOffers()) {
                    helper.assertTrue(
                            offer.getCostA().getCount() <= 64, "A trade must cost at most a stack");
                    if (offer.getResult().is(Items.DIAMOND_SWORD)
                            && enchantmentLevel(offer, DataComponents.ENCHANTMENTS, sharpness)
                                    > 0) {
                        swords++;
                        helper.assertValueEqual(
                                offer.getCostA().getCount(),
                                swordPrice + needed,
                                "the emeralds for a Sharpness V diamond sword");
                    }
                }
                master.discard();
            }
            helper.assertTrue(swords > 0, "No weaponsmith sold a sword with Sharpness");
        } finally {
            SmartTradesConfigManager.config().setMaxEnchantedItemTrades(oldItems);
            SmartTradesConfigManager.config().setRaiseEnchantedItemPrices(oldPrices);
            SmartTradesConfigManager.save();
        }
        helper.succeed();
    }

    /** The emeralds that one enchantment adds to an item that vanilla enchants for a trade. */
    private static int itemCost(
            final ServerLevel level,
            final Entity merchant,
            final Item item,
            final Holder<Enchantment> enchantment,
            final int enchantingLevel) {
        final LootContext context =
                new LootContext.Builder(
                                new LootParams.Builder(level)
                                        .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                                        .withParameter(LootContextParams.THIS_ENTITY, merchant)
                                        .withParameter(
                                                LootContextParams.ADDITIONAL_COST_COMPONENT_ALLOWED,
                                                Unit.INSTANCE)
                                        .create(LootContextParamSets.VILLAGER_TRADE))
                        .create(java.util.Optional.empty());
        final ItemStack stack =
                new EnchantWithLevelsFunction.Builder(ContextIntProviders.exactly(enchantingLevel))
                        .withOptions(HolderSet.direct(enchantment))
                        .includeAdditionalCostComponent()
                        .build()
                        .apply(new ItemStack(item), context);
        if (stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
            throw new AssertionError("Vanilla must enchant the " + item);
        }
        return stack.getOrDefault(DataComponents.ADDITIONAL_TRADE_COST, 0);
    }

    @ServerGameTest(maxTicks = 40)
    public static void configCommandsChangeSaveAndReloadSettings(final GameTestHelper helper) {
        final boolean oldBooks = SmartTradesConfigManager.config().maxEnchantedBookTrades();
        final boolean oldItems = SmartTradesConfigManager.config().maxEnchantedItemTrades();
        final CommandDispatcher<CommandSourceStack> dispatcher =
                helper.getLevel().getServer().getCommands().getDispatcher();
        final CommandSourceStack operator =
                helper.getLevel().getServer().createCommandSourceStack();
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final CommandSourceStack player = fixture.player().createCommandSourceStack();
            configCommand(helper, operator, "config max_enchanted_book_trades enable");
            configCommand(helper, operator, "config max_enchanted_item_trades enable");

            configCommand(helper, operator, "config max_enchanted_book_trades disable");
            helper.assertTrue(
                    !SmartTradesConfigManager.config().maxEnchantedBookTrades()
                            && SmartTradesConfigManager.config().maxEnchantedItemTrades(),
                    "Disabling one setting must leave the other unchanged");
            configCommand(helper, operator, "config reload");
            helper.assertTrue(
                    !SmartTradesConfigManager.config().maxEnchantedBookTrades()
                            && SmartTradesConfigManager.config().maxEnchantedItemTrades(),
                    "A change must be saved, so a reload keeps it");
            configCommand(helper, operator, "config max_enchanted_book_trades toggle");
            helper.assertTrue(
                    SmartTradesConfigManager.config().maxEnchantedBookTrades(),
                    "Toggle must flip the setting");
            fixture.clearMessages();
            configCommand(
                    helper,
                    player.withPermission(PermissionSet.ALL_PERMISSIONS),
                    "config max_enchanted_item_trades status");
            helper.assertTrue(
                    fixture.received("[SmartTrades] Max Enchanted Item Trades: On"),
                    "The reply must show the setting's name, not its key: "
                            + fixture.messageTexts());
            final CommandSourceStack typed = player.withPermission(PermissionSet.ALL_PERMISSIONS);
            final int settings = EnumSmartTradesSetting.values().length + 1;
            for (final String command : List.of("config", "config status", "config reload")) {
                final String answer = answer(helper, fixture, typed, command, settings);
                helper.assertTrue(
                        answer.contains("Default Keep List:\nMending, "),
                        "The list must show names: " + answer);
            }
            answer(helper, fixture, typed, "help", 1);
            command(fixture.player(), "filter add minecraft:paper");
            final String list =
                    answer(
                            helper,
                            fixture,
                            typed,
                            "filter list",
                            PlayerTradeFilters.shared().defaults(fixture.player()).size() + 1);
            helper.assertTrue(
                    list.contains("Books kept at their highest level:\nMending, ")
                            && list.contains("Trades you added (1):")
                            && list.contains("- Paper"),
                    "The list must hold the defaults and the player's own trades: " + list);
            PlayerTradeFilters.shared().clear(fixture.player());

            final SmartTradesConfig config = SmartTradesConfigManager.config();
            final List<String> configured = config.defaultProtectedEnchantments();
            config.setDefaultProtectedEnchantments(List.of("smarttrades:missing"));
            try {
                final String missing = answer(helper, fixture, typed, "config", settings);
                helper.assertTrue(
                        missing.endsWith("\nsmarttrades:missing"),
                        "An enchantment without a name must show its ID once: " + missing);
            } finally {
                config.setDefaultProtectedEnchantments(configured);
            }

            final var suggestions =
                    dispatcher
                            .getCompletionSuggestions(
                                    dispatcher.parse("smarttrades config ", operator))
                            .join()
                            .getList()
                            .stream()
                            .map(suggestion -> suggestion.getText())
                            .toList();
            helper.assertTrue(
                    suggestions.containsAll(
                            List.of(
                                    "max_enchanted_book_trades",
                                    "max_enchanted_item_trades",
                                    "reload",
                                    "status")),
                    "Tab completion must list the settings, reload and status: " + suggestions);

            try {
                dispatcher.execute("smarttrades config max_enchanted_book_trades disable", player);
                helper.fail(Component.literal("A non-operator must not change settings"));
            } catch (CommandSyntaxException expected) {
                helper.assertTrue(
                        SmartTradesConfigManager.config().maxEnchantedBookTrades(),
                        "A rejected config command must not change a setting");
            }
        } finally {
            SmartTradesConfigManager.config().setMaxEnchantedBookTrades(oldBooks);
            SmartTradesConfigManager.config().setMaxEnchantedItemTrades(oldItems);
            SmartTradesConfigManager.save();
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void everyCommandClicksOnceInTheSharedColours(final GameTestHelper helper) {
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        final boolean oldBooks = config.maxEnchantedBookTrades();
        final boolean oldItems = config.maxEnchantedItemTrades();
        final boolean oldPrices = config.raiseEnchantedItemPrices();
        final List<String> commands =
                new ArrayList<>(
                        List.of(
                                "smarttrades",
                                "smarttrades help",
                                "smarttrades reroll",
                                "smarttrades filter list",
                                "smarttrades filter clear",
                                "smarttrades config",
                                "smarttrades config status"));
        for (final String change : List.of("add", "remove", "toggle")) {
            commands.add("smarttrades filter " + change + " minecraft:paper");
            commands.add(
                    "smarttrades filter " + change + " minecraft:enchanted_book minecraft:thorns");
        }
        commands.add("smarttrades filter list");
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            for (final String change : List.of("", " status", " enable", " disable", " toggle")) {
                commands.add("smarttrades config " + setting.key() + change);
            }
        }
        commands.add("smarttrades config reload");
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            CommandAnswers.check(fixture, Set.of("smarttrades"), commands);
            PlayerTradeFilters.shared().clear(fixture.player());
        } finally {
            // The reload puts another object in place of the one above.
            SmartTradesConfigManager.config().setMaxEnchantedBookTrades(oldBooks);
            SmartTradesConfigManager.config().setMaxEnchantedItemTrades(oldItems);
            SmartTradesConfigManager.config().setRaiseEnchantedItemPrices(oldPrices);
            SmartTradesConfigManager.save();
        }
        helper.succeed();
    }

    @ServerGameTest
    public static void aCommandBlockCannotChangeSettings(final GameTestHelper helper) {
        final BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Blocks.COMMAND_BLOCK);
        final CommandSourceStack block =
                helper.getBlockEntity(pos, CommandBlockEntity.class)
                        .getCommandBlock()
                        .createCommandSourceStack(helper.getLevel(), CommandSource.NULL);
        final boolean before = SmartTradesConfigManager.config().maxEnchantedBookTrades();
        try {
            helper.getLevel()
                    .getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute("smarttrades config max_enchanted_book_trades toggle", block);
            helper.fail(Component.literal("A command block must not change settings"));
        } catch (CommandSyntaxException expected) {
            helper.assertTrue(
                    SmartTradesConfigManager.config().maxEnchantedBookTrades() == before,
                    "A refused command must not change a setting");
        } finally {
            SmartTradesConfigManager.config().setMaxEnchantedBookTrades(before);
            SmartTradesConfigManager.save();
        }
        helper.succeed();
    }

    @ServerGameTest(maxTicks = 40)
    public static void filtersPersistToTheConfigFileAndReload(final GameTestHelper helper) {
        final PlayerTradeFilters filters = PlayerTradeFilters.shared();
        final CommandSourceStack operator =
                helper.getLevel().getServer().createCommandSourceStack();
        final Path file = filters.file();
        helper.assertTrue(file != null, "The server start must have loaded the filter file");
        final String original = readFile(file);
        try (GameTestPlayer fixture = GameTestPlayer.mock(helper)) {
            final ServerPlayer player = fixture.player();
            try {
                filters.clear(player);
                helper.assertTrue(
                        command(player, "filter add minecraft:book") == 1, "Add must succeed");
                final String saved = readFile(file);
                helper.assertTrue(
                        saved.contains(player.getUUID().toString())
                                && saved.contains("minecraft:book"),
                        "A new filter must be written to the config file: " + saved);

                writeFile(
                        file,
                        "{\"schemaVersion\":1,\"players\":{\"%s\":{\"filters\":[{\"item\":\"minecraft:paper\"}]}}}"
                                .formatted(player.getUUID()));
                configCommand(helper, operator, "config reload");
                helper.assertTrue(
                        filters.get(player)
                                .equals(List.of(TradeFilter.fromStack(new ItemStack(Items.PAPER)))),
                        "Reload must apply a hand-edited filter file");

                writeFile(file, "{broken");
                configCommand(helper, operator, "config reload");
                helper.assertTrue(
                        filters.get(player).size() == 1,
                        "A reload that fails must keep the filters in memory");
                fixture.clearMessages();
                helper.assertTrue(
                        command(player, "filter add minecraft:book") == 0,
                        "A filter change after a failed reload must report it was not saved");
                helper.assertTrue(
                        readFile(file).equals("{broken"),
                        "A file that failed to load must not be overwritten");
            } finally {
                writeFile(file, original);
                filters.reload();
            }
        }
        helper.succeed();
    }

    private static String readFile(final Path file) {
        try {
            return Files.readString(file);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void writeFile(final Path file, final String content) {
        try {
            Files.writeString(file, content);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static String answer(
            final GameTestHelper helper,
            final GameTestPlayer fixture,
            final CommandSourceStack source,
            final String command,
            final int result) {
        fixture.clearMessages();
        try {
            helper.assertValueEqual(
                    helper.getLevel()
                            .getServer()
                            .getCommands()
                            .getDispatcher()
                            .execute("smarttrades " + command, source),
                    result,
                    "the result of /smarttrades " + command);
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("Command failed: " + command, exception);
        }
        final String answer = String.join("\n", fixture.messageTexts());
        helper.assertTrue(
                answer.startsWith("[SmartTrades] ") && answer.split("\\[SmartTrades]").length == 2,
                "/smarttrades " + command + " must name the mod once: " + answer);
        return answer;
    }

    private static void configCommand(
            final GameTestHelper helper, final CommandSourceStack source, final String command) {
        try {
            helper.getLevel()
                    .getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute("smarttrades " + command, source);
        } catch (CommandSyntaxException exception) {
            helper.fail(Component.literal("Command failed: " + command + ": " + exception));
        }
    }

    private static int command(final ServerPlayer player, final String command) {
        try {
            return player.level()
                    .getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute(
                            "smarttrades " + command,
                            player.createCommandSourceStack().withSuppressedOutput());
        } catch (CommandSyntaxException exception) {
            throw new AssertionError(
                    "Player command must be registered and executable: " + command, exception);
        }
    }

    private static ItemStack enchantedStack(
            final ItemStack stack,
            final DataComponentType<ItemEnchantments> componentType,
            final Holder<Enchantment> enchantment) {
        return enchantedStack(stack, componentType, enchantment, 1);
    }

    private static ItemStack enchantedStack(
            final ItemStack stack,
            final DataComponentType<ItemEnchantments> componentType,
            final Holder<Enchantment> enchantment,
            final int enchantmentLevel) {
        final ItemEnchantments.Mutable enchantments =
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(enchantment, enchantmentLevel);
        stack.set(componentType, enchantments.toImmutable());
        return stack;
    }

    private static MerchantOffers paperOffer() {
        return offerOf(new ItemStack(Items.PAPER));
    }

    private static boolean offersPaper(final Villager villager) {
        return villager.getOffers().stream().anyMatch(offer -> offer.getResult().is(Items.PAPER));
    }

    private static Holder<VillagerProfession> unregisteredProfession(
            final GameTestHelper helper,
            final String name,
            final Int2ObjectMap<ResourceKey<TradeSet>> trades) {
        return new UnregisteredProfession(
                helper.getLevel().registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION),
                ResourceKey.create(Registries.VILLAGER_PROFESSION, SmartTrades.of(name)),
                new VillagerProfession(
                        Component.literal(name),
                        poi -> false,
                        poi -> false,
                        ImmutableSet.of(),
                        ImmutableSet.of(),
                        null,
                        trades));
    }

    private static boolean deniedWith(
            final GameTestPlayer fixture, final Villager villager, final String key) {
        fixture.clearMessages();
        return !TradeRerollService.reroll(fixture.player(), villager, true)
                && toldWith(fixture, key);
    }

    private static boolean toldWith(final GameTestPlayer fixture, final String key) {
        return fixture.messages().stream()
                .anyMatch(
                        message ->
                                message.getString().startsWith("[SmartTrades] ")
                                        && holds(message, key));
    }

    private static boolean holds(final Component message, final String key) {
        return message.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(key)
                || message.getSiblings().stream().anyMatch(part -> holds(part, key));
    }

    private static int enchantmentLevel(
            final ItemStack stack,
            final DataComponentType<ItemEnchantments> componentType,
            final Holder<Enchantment> enchantment) {
        return stack.getOrDefault(componentType, ItemEnchantments.EMPTY).getLevel(enchantment);
    }

    /**
     * Draws from a fixed-seed source but rolls the minimum enchantment level, so a price drawn for
     * the maximum level is distinguishable, and remembers the last draw for a price check.
     */
    private static final class TradePriceRandom implements RandomSource {
        private final RandomSource delegate = RandomSource.create(48271L);
        private final int levelSpan;
        int lastBound = -1;
        int lastDraw = -1;

        private TradePriceRandom(final int levelSpan) {
            this.levelSpan = levelSpan;
        }

        @Override
        public int nextInt(final int bound) {
            this.lastBound = bound;
            this.lastDraw = bound == this.levelSpan ? 0 : this.delegate.nextInt(bound);
            return this.lastDraw;
        }

        @Override
        public RandomSource fork() {
            return this.delegate.fork();
        }

        @Override
        public PositionalRandomFactory forkPositional() {
            return this.delegate.forkPositional();
        }

        @Override
        public void setSeed(final long seed) {
            this.delegate.setSeed(seed);
        }

        @Override
        public int nextInt() {
            return this.delegate.nextInt();
        }

        @Override
        public long nextLong() {
            return this.delegate.nextLong();
        }

        @Override
        public boolean nextBoolean() {
            return this.delegate.nextBoolean();
        }

        @Override
        public float nextFloat() {
            return this.delegate.nextFloat();
        }

        @Override
        public double nextDouble() {
            return this.delegate.nextDouble();
        }

        @Override
        public double nextGaussian() {
            return this.delegate.nextGaussian();
        }
    }

    private static int enchantmentLevel(
            final MerchantOffer offer,
            final DataComponentType<ItemEnchantments> componentType,
            final Holder<Enchantment> enchantment) {
        return offer.getResult()
                .getOrDefault(componentType, ItemEnchantments.EMPTY)
                .getLevel(enchantment);
    }

    private static boolean generatedTradesHaveOnlyMaxedEnchantments(
            final GameTestHelper helper,
            final ServerLevel level,
            final net.minecraft.resources.ResourceKey<VillagerProfession> profession,
            final int professionLevel,
            final DataComponentType<ItemEnchantments> componentType) {
        boolean foundEnchantments = false;
        for (int i = 0; i < 20; i++) {
            final Villager villager =
                    createVillager(
                            helper,
                            level,
                            profession,
                            professionLevel,
                            1 + (i % 5),
                            2,
                            1 + (i / 5));
            for (MerchantOffer offer : villager.getOffers()) {
                final ItemEnchantments enchantments =
                        offer.getResult().getOrDefault(componentType, ItemEnchantments.EMPTY);
                if (enchantments.isEmpty()) {
                    continue;
                }
                foundEnchantments = true;
                for (Holder<Enchantment> enchantment : enchantments.keySet()) {
                    helper.assertTrue(
                            enchantments.getLevel(enchantment) == enchantment.value().getMaxLevel(),
                            "Generated villager trade enchantment should be max level");
                }
            }
        }
        return foundEnchantments;
    }

    private static Villager createVillager(
            final GameTestHelper helper,
            final ServerLevel level,
            final net.minecraft.resources.ResourceKey<VillagerProfession> profession,
            final int levelNumber,
            final int x,
            final int y,
            final int z) {
        final Villager villager = helper.spawn(EntityTypes.VILLAGER, x, y, z);
        villager.setNoAi(true);
        villager.getRandom().setSeed(31L * x + 17L * y + z);
        final VillagerData villagerData =
                villager.getVillagerData()
                        .withProfession(level.registryAccess(), profession)
                        .withLevel(levelNumber);
        villager.setVillagerData(villagerData);
        return villager;
    }

    // Registries are frozen while GameTests run, so a modded profession is simulated with a keyed
    // holder outside the registry.
    private static final class UnregisteredProfession extends Holder.Reference<VillagerProfession> {
        private UnregisteredProfession(
                final HolderOwner<VillagerProfession> owner,
                final ResourceKey<VillagerProfession> key,
                final VillagerProfession profession) {
            super(Type.STAND_ALONE, owner, key, profession);
        }
    }
}
