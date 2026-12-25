package io.github.brainage04.smarttrades;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.FilmMeasurements;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * The showcase film. Each feature is shown switched off or missing first, then working. Both halves
 * of a pair roll their trades from the same random seed, so vanilla rolls the same trade twice and
 * only the mod makes the difference.
 */
@SuppressWarnings("UnstableApiUsage")
public final class SmartTradesShowcase {
    private static final int FLOOR_Y = -61;
    private static final int FLOOR_HALF_WIDTH = 24;
    private static final int STRIPE_WIDTH = 4;
    private static final Vec3 STAND = new Vec3(0.5D, FLOOR_Y + 1, 2.9D);
    private static final Vec3 VILLAGER = new Vec3(0.5D, FLOOR_Y + 1, 0.5D);
    private static final double VILLAGER_CHEST = 1.4D;
    private static final float NORTH = 180.0F;

    private static final int MERCHANT_WIDTH = 276;
    private static final int MERCHANT_HEIGHT = 166;
    private static final int OFFER_RESULT_X = 81;
    private static final int FIRST_OFFER_Y = 28;
    private static final int OFFER_SPACING = 20;
    private static final int CONTROLS_Y =
            MERCHANT_HEIGHT
                    + SmartTrades.CONTROL_BUTTON_GAP
                    + SmartTrades.CONTROL_BUTTON_HEIGHT / 2;

    private static final int READ_TICKS = 25;
    private static final int LIST_STEP_TICKS = 18;
    private static final int LIST_STEP_BACK_TICKS = 15;
    private static final int COMMAND_TICKS = 14;
    private static final int SCREEN_TICKS = 8;
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int IDLE_TICKS = 5;
    private static final double HORIZON = 100.0D;
    private static final String MAXED_BOOK = "Sharpness V";
    private static final int TIMEOUT_TICKS = 100;
    private static final int VIEW_DISTANCE = 12;
    private static final int MAX_SEED = 200_000;

    private static final String BOOKS = "max_enchanted_book_trades";
    private static final String ITEMS = "max_enchanted_item_trades";

    private SmartTradesShowcase() {}

    public static Properties serverProperties(final Properties properties) {
        properties.setProperty("view-distance", Integer.toString(VIEW_DISTANCE));
        return properties;
    }

    /** Builds the floor before the client joins. */
    public static void buildStage(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        for (final BlockPos pos :
                BlockPos.betweenClosed(
                        -FLOOR_HALF_WIDTH,
                        FLOOR_Y,
                        -FLOOR_HALF_WIDTH,
                        FLOOR_HALF_WIDTH,
                        FLOOR_Y,
                        FLOOR_HALF_WIDTH)) {
            level.setBlockAndUpdate(
                    pos,
                    Math.floorMod(pos.getZ(), 2 * STRIPE_WIDTH) < STRIPE_WIDTH
                            ? Blocks.SMOOTH_QUARTZ.defaultBlockState()
                            : Blocks.CONCRETE.black().defaultBlockState());
        }
    }

    public static void film(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        ClientGameTestStages.allowSettingForTake(
                context, "renderDistance", "the floor must reach the edge of the picture");
        context.runOnClient(
                client -> {
                    client.options.renderDistance().set(VIEW_DISTANCE);
                    // The server sends chunks only out to the distance the client last told it.
                    client.options.broadcastOptions();
                });
        server.runOnServer(s -> command(s, "op " + player(s).getScoreboardName()));
        final long sharpness =
                server.computeOnServer(
                        s ->
                                seed(
                                        s,
                                        VillagerProfession.LIBRARIAN,
                                        1,
                                        offers -> level(s, offers, Enchantments.SHARPNESS) == 1));
        final long sword =
                server.computeOnServer(
                        s ->
                                seed(
                                        s,
                                        VillagerProfession.WEAPONSMITH,
                                        5,
                                        offers -> lowEnchantments(offers) >= 2));
        final long mending =
                server.computeOnServer(
                        s ->
                                seed(
                                        s,
                                        VillagerProfession.LIBRARIAN,
                                        1,
                                        offers -> level(s, offers, Enchantments.MENDING) == 1));

        final long thorns =
                server.computeOnServer(
                        s ->
                                seed(
                                        s,
                                        VillagerProfession.LIBRARIAN,
                                        1,
                                        offers -> level(s, offers, Enchantments.THORNS) == 1));

        firstTrade(context, server, thorns);
        showTrade(
                context,
                server,
                "smarttrades.books_off",
                "Enchanted books, setting off",
                "This librarian rolls Sharpness I",
                VillagerProfession.LIBRARIAN,
                1,
                sharpness,
                BOOKS,
                false);
        showTrade(
                context,
                server,
                "smarttrades.books_on",
                "Enchanted books at their maximum level",
                "The same roll is now a " + MAXED_BOOK + " book",
                VillagerProfession.LIBRARIAN,
                1,
                sharpness,
                BOOKS,
                true);
        showTrade(
                context,
                server,
                "smarttrades.items_off",
                "Enchanted gear, setting off",
                "This weaponsmith rolls low enchantments",
                VillagerProfession.WEAPONSMITH,
                5,
                sword,
                ITEMS,
                false);
        showTrade(
                context,
                server,
                "smarttrades.items_on",
                "Enchanted gear at its maximum level",
                "The same roll has every enchantment at its maximum",
                VillagerProfession.WEAPONSMITH,
                5,
                sword,
                ITEMS,
                true);
        plainClick(context, server, sharpness);
        sneakClick(context, server, sharpness);
        unprotected(context, server, thorns);
        filtered(context, server, thorns);
        protectedFromTheStart(context, server, mending);
        buttonsBlocked(context, server, mending);
        buttonsReroll(context, server);
    }

    /** Types the setting's command when it switches the setting on, then opens the trades. */
    private static void showTrade(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final String id,
            final String title,
            final String subtitle,
            final ResourceKey<VillagerProfession> profession,
            final int professionLevel,
            final long seed,
            final String setting,
            final boolean enabled) {
        server.runOnServer(
                s -> {
                    SmartTradesConfigManager.config().setMaxEnchantedBookTrades(false);
                    SmartTradesConfigManager.config().setMaxEnchantedItemTrades(false);
                });
        arrive(context, server, profession, professionLevel);
        startStage(context, id, title, subtitle);
        if (enabled) {
            typeCommand(context, "smarttrades config " + setting + " enable");
            ClientGameTestCommands.awaitChat(context, " is now On.");
        }
        roll(server, seed);
        openTrades(context);
        final int offer = enchantedOffer(context);
        ClientGameTestMouse.glideTo(context, offerResult(context, offer));
        context.runOnClient(
                client -> {
                    final ItemEnchantments shown =
                            enchantments(menu(client.player.containerMenu).getOffers().get(offer));
                    final boolean maxed =
                            shown.entrySet().stream()
                                    .allMatch(
                                            entry ->
                                                    entry.getIntValue()
                                                            == entry.getKey()
                                                                    .value()
                                                                    .getMaxLevel());
                    check(maxed == enabled, id + " shows " + shown);
                });
        endStage(context, id);
        closeTrades(context);
    }

    /** The list goes to a player once, so this is the film's first villager. */
    private static void firstTrade(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        maximumLevels(server);
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.first_trade";
        startStage(
                context,
                id,
                "Your first trade",
                "Chat lists the enchanted books that a reroll keeps from the start");
        ClientGameTestStages.allowHiddenChange(
                context,
                "config " + PlayerTradeFilters.FILE_NAME,
                "the mod notes that this player has seen the list");
        openTrades(context);
        ClientGameTestStages.hold(context, SCREEN_TICKS);
        closeTrades(context);
        ClientGameTestCommands.awaitChat(context, "Here are the enchantments");
        ClientGameTestCommands.awaitChat(context, "Mending");
        // The list takes a while to read, and a film may not stand still for that long. To the left
        // the next chunk begins, whose new neighbours would load on camera.
        context.getInput().holdKeyFor(options -> options.keyRight, LIST_STEP_TICKS);
        context.getInput().holdKeyFor(options -> options.keyLeft, LIST_STEP_BACK_TICKS);
        endStage(context, id);
    }

    private static void plainClick(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.click";
        startStage(context, id, "Right-click", "The librarian opens its trades as usual");
        openTrades(context);
        ClientGameTestMouse.glideTo(context, offerResult(context, enchantedOffer(context)));
        endStage(context, id);
        closeTrades(context);
    }

    private static void sneakClick(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final ItemStack before =
                server.computeOnServer(s -> villager(s).getOffers().getFirst().getResult().copy());
        final String id = "smarttrades.reroll";
        startStage(
                context,
                id,
                "Sneak and right-click with an emerald",
                "The librarian gets new trades, and you keep the emerald");
        reroll(context);
        ClientGameTestCommands.awaitChat(context, "[SmartTrades] Villager trades rerolled.");
        openTrades(context);
        ClientGameTestMouse.glideTo(context, offerResult(context, 0));
        server.runOnServer(
                s -> {
                    check(
                            !ItemStack.matches(
                                    before, villager(s).getOffers().getFirst().getResult()),
                            "The reroll must change the first trade");
                    check(
                            player(s).getMainHandItem().getCount() == 1,
                            "The reroll must not take the emerald");
                });
        endStage(context, id);
        closeTrades(context);
    }

    private static void unprotected(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.unprotected";
        startStage(
                context,
                id,
                "Without a filter",
                "A reroll throws away this librarian's Thorns book");
        openTrades(context);
        ClientGameTestMouse.glideTo(context, offerResult(context, enchantedOffer(context)));
        ClientGameTestStages.hold(context, READ_TICKS);
        closeTrades(context);
        reroll(context);
        ClientGameTestCommands.awaitChat(context, "[SmartTrades] Villager trades rerolled.");
        endStage(context, id);
    }

    private static void filtered(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.filter";
        startStage(context, id, "With a filter for Thorns", "The reroll stops and the trades open");
        typeCommand(context, "smarttrades filter add minecraft:enchanted_book minecraft:thorns");
        ClientGameTestCommands.awaitChat(context, "Protected ");
        blockedReroll(context, id);
    }

    private static void protectedFromTheStart(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.default_filter";
        startStage(
                context,
                id,
                "Mending is on the list",
                "The reroll stops here without a filter of your own");
        blockedReroll(context, id);
    }

    private static void blockedReroll(final ClientGameTestContext context, final String id) {
        reroll(context);
        waitForTrades(context);
        ClientGameTestCommands.awaitChat(context, "[SmartTrades] Reroll blocked");
        ClientGameTestMouse.glideTo(context, offerResult(context, enchantedOffer(context)));
        endStage(context, id);
        closeTrades(context);
    }

    /** The trading screen stays open into the next stage. */
    private static void buttonsBlocked(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final long seed) {
        arrive(context, server, VillagerProfession.LIBRARIAN, 1);
        roll(server, seed);
        final String id = "smarttrades.button_blocked";
        startStage(
                context,
                id,
                "Reroll trades button, trade protected",
                "The protected Mending book stays");
        openTrades(context);
        ClientGameTestMouse.click(context, rerollButton(context), InputConstants.MOUSE_BUTTON_LEFT);
        ClientGameTestCommands.awaitChat(context, "[SmartTrades] Reroll blocked");
        endStage(context, id);
    }

    private static void buttonsReroll(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        final int offer = enchantedOffer(context);
        final String id = "smarttrades.button_reroll";
        startStage(
                context,
                id,
                "Toggle filter, then Reroll trades",
                "The filter for the selected trade is off, and new trades appear at once");
        ClientGameTestMouse.click(
                context, offerResult(context, offer), InputConstants.MOUSE_BUTTON_LEFT);
        ClientGameTestMouse.click(context, filterButton(context), InputConstants.MOUSE_BUTTON_LEFT);
        ClientGameTestCommands.awaitChat(context, "Removed protection for ");
        ClientGameTestMouse.click(context, rerollButton(context), InputConstants.MOUSE_BUTTON_LEFT);
        ClientGameTestCommands.awaitChat(context, "[SmartTrades] Villager trades rerolled.");
        ClientGameTestMouse.glideTo(context, offerResult(context, 0));
        endStage(context, id);
        closeTrades(context);
    }

    private static void maximumLevels(final TestDedicatedServerContext server) {
        server.runOnServer(
                s -> {
                    SmartTradesConfigManager.config().setMaxEnchantedBookTrades(true);
                    SmartTradesConfigManager.config().setMaxEnchantedItemTrades(true);
                });
    }

    /** Puts a new villager and the player in place, off camera. */
    private static void arrive(
            final ClientGameTestContext context,
            final TestDedicatedServerContext server,
            final ResourceKey<VillagerProfession> profession,
            final int professionLevel) {
        final int id =
                server.computeOnServer(
                        s -> {
                            final ServerLevel level = s.overworld();
                            clearVillagers(level);
                            final ServerPlayer player = player(s);
                            player.setGameMode(GameType.SURVIVAL);
                            player.getInventory().clearContent();
                            player.getInventory().setItem(0, new ItemStack(Items.EMERALD));
                            player.teleportTo(
                                    level, STAND.x, STAND.y, STAND.z, Set.of(), NORTH, 0.0F, true);
                            final Villager villager = villager(level, profession, professionLevel);
                            level.addFreshEntity(villager);
                            return villager.getId();
                        });
        context.waitFor(
                client ->
                        client.level.getEntity(id) != null
                                && client.player.position().distanceTo(STAND) < 0.01D
                                && client.player.getMainHandItem().is(Items.EMERALD),
                LOAD_TIMEOUT_TICKS);
        // A chunk is first drawn when the camera turns to it, so it looks past the film's view.
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            ClientGameTestPlayerActions.lookAt(context, STAND.relative(side, HORIZON));
            ClientGameTestWaits.waitForWholeView(context, IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        }
        ClientGameTestPlayerActions.lookAt(context, VILLAGER.add(0.0D, VILLAGER_CHEST, 0.0D));
        ClientGameTestCommands.clearChat(context);
        ClientGameTestWaits.waitForWholeView(context, IDLE_TICKS, LOAD_TIMEOUT_TICKS);
        ClientGameTestPlayerActions.requireLookingAtEntity(context, id);
    }

    private static Villager villager(
            final ServerLevel level,
            final ResourceKey<VillagerProfession> profession,
            final int professionLevel) {
        final Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        villager.snapTo(VILLAGER.x, VILLAGER.y, VILLAGER.z, 0.0F, 0.0F);
        villager.setYHeadRot(0.0F);
        villager.setYBodyRot(0.0F);
        villager.setNoAi(true);
        villager.setVillagerData(
                villager.getVillagerData()
                        .withProfession(level.registryAccess(), profession)
                        .withLevel(professionLevel));
        return villager;
    }

    private static void roll(final TestDedicatedServerContext server, final long seed) {
        server.runOnServer(s -> roll(s, villager(s), seed));
    }

    /** Generates the villager's trades. Trade sets roll on the server's named random sequences. */
    private static MerchantOffers roll(
            final MinecraftServer server, final Villager villager, final long seed) {
        command(server, "random reset * " + seed);
        return villager.getOffers();
    }

    private static void command(final MinecraftServer server, final String command) {
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    /** The first seed whose vanilla trades match. */
    private static long seed(
            final MinecraftServer server,
            final ResourceKey<VillagerProfession> profession,
            final int professionLevel,
            final Predicate<MerchantOffers> wanted) {
        SmartTradesConfigManager.config().setMaxEnchantedBookTrades(false);
        SmartTradesConfigManager.config().setMaxEnchantedItemTrades(false);
        for (long seed = 0; seed < MAX_SEED; seed++) {
            final Villager villager = villager(server.overworld(), profession, professionLevel);
            if (wanted.test(roll(server, villager, seed))) {
                return seed;
            }
        }
        throw new AssertionError("No seed gives the wanted " + profession.identifier() + " trade");
    }

    private static int level(
            final MinecraftServer server,
            final MerchantOffers offers,
            final ResourceKey<Enchantment> enchantment) {
        return offers.stream()
                .mapToInt(
                        offer ->
                                enchantments(offer)
                                        .getLevel(
                                                server.registryAccess()
                                                        .lookupOrThrow(Registries.ENCHANTMENT)
                                                        .getOrThrow(enchantment)))
                .max()
                .orElse(0);
    }

    /** How many of the enchantments on the one enchanted trade are below their maximum. */
    private static long lowEnchantments(final MerchantOffers offers) {
        return offers.stream()
                .flatMap(offer -> enchantments(offer).entrySet().stream())
                .filter(entry -> entry.getIntValue() < entry.getKey().value().getMaxLevel())
                .count();
    }

    private static ItemEnchantments enchantments(final MerchantOffer offer) {
        final ItemStack result = offer.getResult();
        return result.getOrDefault(
                result.is(Items.ENCHANTED_BOOK)
                        ? DataComponents.STORED_ENCHANTMENTS
                        : DataComponents.ENCHANTMENTS,
                ItemEnchantments.EMPTY);
    }

    private static int enchantedOffer(final ClientGameTestContext context) {
        return context.computeOnClient(
                client -> {
                    final MerchantOffers offers = menu(client.player.containerMenu).getOffers();
                    for (int index = 0; index < offers.size(); index++) {
                        if (!enchantments(offers.get(index)).isEmpty()) {
                            return index;
                        }
                    }
                    throw new AssertionError("The villager must sell something enchanted");
                });
    }

    private static MerchantMenu menu(final Object menu) {
        if (menu instanceof MerchantMenu merchant) {
            return merchant;
        }
        throw new AssertionError("The trading screen must be open");
    }

    /** The typed command stays up long enough to read. */
    private static void typeCommand(final ClientGameTestContext context, final String command) {
        ClientGameTestStages.hold(
                () -> ClientGameTestCommands.typeCommand(context, command, COMMAND_TICKS));
    }

    private static void openTrades(final ClientGameTestContext context) {
        ClientGameTestPlayerActions.click(context, options -> options.keyUse);
        waitForTrades(context);
    }

    private static void waitForTrades(final ClientGameTestContext context) {
        context.waitForScreen(MerchantScreen.class);
        context.waitFor(
                client ->
                        client.player.containerMenu instanceof MerchantMenu merchant
                                && !merchant.getOffers().isEmpty(),
                TIMEOUT_TICKS);
    }

    private static void closeTrades(final ClientGameTestContext context) {
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitFor(client -> client.gui.screen() == null, TIMEOUT_TICKS);
        context.waitTicks(2);
    }

    private static void reroll(final ClientGameTestContext context) {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(4);
        ClientGameTestPlayerActions.click(context, options -> options.keyUse);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(4);
    }

    private static Vec2 screenPoint(final ClientGameTestContext context, final int x, final int y) {
        return context.computeOnClient(
                client ->
                        new Vec2(
                                (client.gui.screen().width - MERCHANT_WIDTH) / 2 + x,
                                (client.gui.screen().height - MERCHANT_HEIGHT) / 2 + y));
    }

    private static Vec2 offerResult(final ClientGameTestContext context, final int offer) {
        return screenPoint(context, OFFER_RESULT_X, FIRST_OFFER_Y + offer * OFFER_SPACING);
    }

    private static Vec2 rerollButton(final ClientGameTestContext context) {
        return screenPoint(
                context,
                SmartTrades.REROLL_BUTTON_X + SmartTrades.CONTROL_BUTTON_WIDTH / 2,
                CONTROLS_Y);
    }

    private static Vec2 filterButton(final ClientGameTestContext context) {
        return screenPoint(
                context,
                SmartTrades.FILTER_BUTTON_X + SmartTrades.CONTROL_BUTTON_WIDTH / 2,
                CONTROLS_Y);
    }

    private static void startStage(
            final ClientGameTestContext context,
            final String id,
            final String title,
            final String subtitle) {
        ClientGameTestStages.markStage(id);
        if (subtitle.contains(MAXED_BOOK)) {
            FilmMeasurements.showNamedStep(
                    context, id, title, subtitle, "", MAXED_BOOK, "The book's name");
        } else {
            ClientGameTestRecorder.showStep(context, id, title, subtitle);
        }
    }

    private static void endStage(final ClientGameTestContext context, final String id) {
        ClientGameTestStages.endStage(context, id);
    }

    private static void clearVillagers(final ServerLevel level) {
        final List<Villager> villagers =
                level.getEntitiesOfClass(
                        Villager.class, AABB.ofSize(VILLAGER, 48.0D, 48.0D, 48.0D));
        villagers.forEach(Villager::discard);
    }

    static Villager villager(final MinecraftServer server) {
        return server.overworld()
                .getEntitiesOfClass(Villager.class, AABB.ofSize(VILLAGER, 4.0D, 4.0D, 4.0D))
                .getFirst();
    }

    private static ServerPlayer player(final MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
