package io.github.brainage04.smarttrades;

import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestScenes;
import io.github.brainage04.minecraftmodconventions.GalleryCamp;
import io.github.brainage04.minecraftmodconventions.GalleryKit;
import io.github.brainage04.minecraftmodconventions.GalleryView;
import io.github.brainage04.minecraftmodconventions.NaturalGallery;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class SmartTradesGallery implements FabricClientGameTest {
    // The places are picked for the clearing-frozen-peak-ring world in gallery-worlds.json.
    private static final GalleryView LIBRARY =
            new GalleryView(-1903.5D, 94.0D, 1704.5D, 90.0F, 0.0F);
    private static final GalleryView SMITHY = new GalleryView(104.5D, 93.0D, 0.5D, 0.0F, 0.0F);

    private static final int ITEM_NAME_TICKS = 45;
    private static final int REPLY_TICKS = 4;
    private static final int MOST_EXTRA_REROLLS = 30;
    private static final int TOOLTIP_TICKS = 6;
    private static final double VILLAGER_DISTANCE = 2.4D;
    private static final double VILLAGER_FACE = 1.5D;

    // MerchantScreen draws the first offer at 5, 18 and each offer 20 lower, its result 68 to the
    // right.
    private static final int SCREEN_WIDTH = 276;
    private static final int SCREEN_HEIGHT = 166;
    private static final int RESULT_X = 5 + 68 + 8;
    private static final int FIRST_OFFER_Y = 18 + 10;
    private static final int OFFER_HEIGHT = 20;

    private NaturalGallery gallery;

    @Override
    public void runTest(final ClientGameTestContext context) {
        NaturalGallery.run(context, Difficulty.PEACEFUL, _ -> LIBRARY, this::takePictures);
    }

    private void takePictures(final NaturalGallery session) {
        this.gallery = session;
        final boolean book = this.gallery.wants("01-max-level-book");
        final boolean filter = this.gallery.wants("02-filter-protects-a-trade");
        final boolean reroll = this.gallery.wants("03-reroll-with-an-emerald");
        final boolean rerolled = this.gallery.wants("04-trade-after-the-reroll");
        if (book || filter || reroll || rerolled) {
            this.librarian(book, filter, reroll, rerolled);
        }
        if (this.gallery.wants("05-max-level-sword")) {
            final Villager smith =
                    this.meet(SMITHY, VillagerProfession.WEAPONSMITH, false, Blocks.GRINDSTONE);
            this.openOffer(smith, false);
            this.gallery.capture("05-max-level-sword");
            this.close(smith);
        }
    }

    private void librarian(
            final boolean book,
            final boolean filter,
            final boolean reroll,
            final boolean rerolled) {
        final Villager librarian =
                this.meet(LIBRARY, VillagerProfession.LIBRARIAN, true, Blocks.LECTERN);
        if (book) {
            this.openOffer(librarian, true);
            this.gallery.capture("01-max-level-book");
            this.closeScreen();
        }
        final String enchantment =
                this.gallery
                        .server()
                        .computeOnServer(
                                _ ->
                                        firstEnchantedTrade(librarian, true)
                                                .get(DataComponents.STORED_ENCHANTMENTS)
                                                .keySet()
                                                .iterator()
                                                .next()
                                                .getRegisteredName());
        if (filter) {
            final String entry = " minecraft:enchanted_book " + enchantment;
            ClientGameTestCommands.runCommand(
                    this.gallery.context(), "smarttrades filter add" + entry);
            this.gallery.context().waitTicks(ITEM_NAME_TICKS);
            ClientGameTestCommands.clearChat(this.gallery.context());
            this.sneakClick("Reroll blocked: this villager offers your protected trade");
            this.gallery.context().waitForScreen(MerchantScreen.class);
            this.closeScreen();
            this.gallery.capture("02-filter-protects-a-trade");
            ClientGameTestCommands.runCommand(
                    this.gallery.context(), "smarttrades filter remove" + entry);
            this.gallery.context().waitTicks(ITEM_NAME_TICKS);
        }
        if (reroll || rerolled) {
            this.reroll();
            if (reroll) {
                this.gallery.capture("03-reroll-with-an-emerald");
            }
        }
        if (rerolled) {
            for (int extra = 0; !this.offersAnotherBook(librarian, enchantment); extra++) {
                if (extra == MOST_EXTRA_REROLLS) {
                    throw new AssertionError("No other book in " + extra + " more rerolls");
                }
                this.waitOutTheCooldown();
                this.reroll();
            }
            this.openOffer(librarian, true);
            this.gallery.capture("04-trade-after-the-reroll");
            this.closeScreen();
        }
        this.close(librarian);
    }

    private void reroll() {
        ClientGameTestCommands.clearChat(this.gallery.context());
        this.sneakClick("Villager trades rerolled.");
        this.gallery.context().waitTicks(REPLY_TICKS);
    }

    private void waitOutTheCooldown() {
        final int over = this.serverTick() + TradeRerollService.REROLL_COOLDOWN_TICKS;
        while (this.serverTick() < over) {
            this.gallery.context().waitTick();
        }
    }

    private int serverTick() {
        return this.gallery.server().computeOnServer(MinecraftServer::getTickCount);
    }

    private boolean offersAnotherBook(final Villager librarian, final String enchantment) {
        return this.gallery
                .server()
                .computeOnServer(
                        _ ->
                                librarian.getOffers().stream()
                                        .map(
                                                offer ->
                                                        offer.getResult()
                                                                .get(
                                                                        DataComponents
                                                                                .STORED_ENCHANTMENTS))
                                        .filter(Objects::nonNull)
                                        .flatMap(stored -> stored.keySet().stream())
                                        .anyMatch(
                                                held ->
                                                        !held.getRegisteredName()
                                                                .equals(enchantment)));
    }

    /** The villager stands at its stall in front of the viewer, who holds emeralds. */
    private Villager meet(
            final GalleryView view,
            final ResourceKey<VillagerProfession> profession,
            final boolean book,
            final Block workstation) {
        this.gallery.onServer(
                viewer -> {
                    trader().equip(viewer);
                    view.place(viewer);
                    stall(viewer.level(), view, workstation);
                });
        this.gallery.look(view, CameraType.FIRST_PERSON);
        this.gallery.settle();
        // A villager made before the viewer is there is saved with its chunk and comes back as
        // another entity.
        final Villager villager =
                this.gallery
                        .server()
                        .computeOnServer(
                                server -> {
                                    final ServerLevel level = server.overworld();
                                    // film-setting: the trades shown need these settings
                                    SmartTradesConfigManager.config()
                                            .setMaxEnchantedBookTrades(true);
                                    SmartTradesConfigManager.config()
                                            .setMaxEnchantedItemTrades(true);
                                    final Vec3 at = view.at(VILLAGER_DISTANCE, 0.0D, 0.0D);
                                    final Villager found =
                                            generatedVillager(
                                                    level, profession, 1, book, at.x, at.y, at.z);
                                    final float yaw = view.yaw() + 180.0F;
                                    found.setYRot(yaw);
                                    found.setYBodyRot(yaw);
                                    found.setYHeadRot(yaw);
                                    return found;
                                });
        this.gallery.aimAt(villager, VILLAGER_FACE);
        this.gallery.context().waitTicks(ITEM_NAME_TICKS);
        ClientGameTestCommands.clearChat(this.gallery.context());
        return villager;
    }

    private static void stall(
            final ServerLevel level, final GalleryView view, final Block workstation) {
        final BlockPos feet = BlockPos.containing(view.position());
        final Direction ahead = Direction.fromYRot(view.yaw());
        final Direction right = ahead.getClockWise();
        GalleryCamp.levelGround(level, feet.relative(ahead, 2), level.getBlockState(feet.below()));
        final BlockPos back = feet.relative(ahead, 4);
        for (int side = -2; side <= 2; side++) {
            final BlockPos shelf = back.relative(right, side);
            final Block block = Math.abs(side) == 2 ? Blocks.STRIPPED_OAK_LOG : Blocks.BOOKSHELF;
            level.setBlockAndUpdate(shelf, block.defaultBlockState());
            level.setBlockAndUpdate(shelf.above(), block.defaultBlockState());
        }
        level.setBlockAndUpdate(
                back.relative(right, -2).above(2), Blocks.LANTERN.defaultBlockState());
        level.setBlockAndUpdate(
                back.relative(right, 2).above(2), Blocks.LANTERN.defaultBlockState());
        level.setBlockAndUpdate(
                feet.relative(ahead, 3).relative(right, 2), workstation.defaultBlockState());
        level.setBlockAndUpdate(
                feet.relative(ahead, 3).relative(right, -2), Blocks.BARREL.defaultBlockState());
    }

    /** Opens the trades with a right click and rests the cursor on the enchanted result. */
    private void openOffer(final Villager villager, final boolean book) {
        final ClientGameTestContext context = this.gallery.context();
        context.getInput().pressKey(options -> options.keyUse);
        context.waitForScreen(MerchantScreen.class);
        final int row =
                this.gallery
                        .server()
                        .computeOnServer(
                                _ -> {
                                    final ItemStack wanted =
                                            firstEnchantedTrade(villager, book);
                                    final MerchantOffers offers = villager.getOffers();
                                    for (int index = 0; index < offers.size(); index++) {
                                        if (ItemStack.matches(
                                                offers.get(index).getResult(), wanted)) {
                                            return index;
                                        }
                                    }
                                    throw new AssertionError("The villager offers no " + wanted);
                                });
        final Vec2 result =
                context.computeOnClient(
                        client ->
                                new Vec2(
                                        (client.getWindow().getGuiScaledWidth() - SCREEN_WIDTH) / 2
                                                + RESULT_X,
                                        (client.getWindow().getGuiScaledHeight() - SCREEN_HEIGHT)
                                                        / 2
                                                + FIRST_OFFER_Y
                                                + row * OFFER_HEIGHT));
        ClientGameTestMouse.glideTo(context, result);
        context.waitTicks(TOOLTIP_TICKS);
    }

    private void sneakClick(final String reply) {
        final ClientGameTestContext context = this.gallery.context();
        context.getInput().holdKey(options -> options.keyShift);
        try {
            context.waitTicks(REPLY_TICKS);
            context.getInput().pressKey(options -> options.keyUse);
            ClientGameTestCommands.awaitChat(context, reply);
        } finally {
            context.getInput().releaseKey(options -> options.keyShift);
        }
    }

    private void closeScreen() {
        this.gallery.context().runOnClient(client -> client.player.closeContainer());
        this.gallery.context().waitTicks(REPLY_TICKS);
        ClientGameTestScenes.require(
                this.gallery.context().computeOnClient(client -> client.gui.screen() == null),
                "The trading screen must be closed");
    }

    private void close(final Entity villager) {
        this.gallery
                .context()
                .runOnClient(
                        client -> {
                            if (client.gui.screen() != null) {
                                client.player.closeContainer();
                            }
                        });
        this.gallery.onServer(_ -> villager.discard());
    }

    private static GalleryKit trader() {
        return GalleryKit.wearing(
                        Items.IRON_HELMET,
                        Items.DIAMOND_CHESTPLATE,
                        Items.IRON_LEGGINGS,
                        Items.DIAMOND_BOOTS)
                .hotbar(
                        new ItemStack(Items.EMERALD, 47),
                        new ItemStack(Items.DIAMOND_SWORD),
                        new ItemStack(Items.IRON_AXE),
                        new ItemStack(Items.DIAMOND_PICKAXE),
                        new ItemStack(Items.BREAD, 26),
                        new ItemStack(Items.BOOK, 12),
                        new ItemStack(Items.PAPER, 54),
                        new ItemStack(Items.TORCH, 33),
                        new ItemStack(Items.WATER_BUCKET))
                .vitals(20.0F, 19, 24, 0.3F, 0.0F);
    }

    private static Villager generatedVillager(
            final ServerLevel level,
            final ResourceKey<VillagerProfession> profession,
            final int professionLevel,
            final boolean bookTrade,
            final double x,
            final double y,
            final double z) {
        for (int attempt = 0; attempt < 40; attempt++) {
            final Villager villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            if (villager == null) {
                throw new AssertionError("Expected villager creation to succeed.");
            }
            villager.setPos(x, y, z);
            villager.setNoAi(true);
            villager.getRandom().setSeed(100L + attempt);
            villager.setVillagerData(
                    villager.getVillagerData()
                            .withProfession(level.registryAccess(), profession)
                            .withLevel(professionLevel));
            level.addFreshEntity(villager);
            if (hasMaxedGeneratedTrade(villager, bookTrade)) {
                return villager;
            }
            villager.discard();
        }
        throw new AssertionError(
                "Expected a generated "
                        + (bookTrade ? "librarian book" : "equipment")
                        + " trade with enchantments.");
    }

    private static boolean hasMaxedGeneratedTrade(
            final Villager villager, final boolean bookTrade) {
        for (MerchantOffer offer : villager.getOffers()) {
            final ItemEnchantments enchantments =
                    offer.getResult()
                            .getOrDefault(enchantmentComponent(bookTrade), ItemEnchantments.EMPTY);
            if (!enchantments.isEmpty()) {
                for (Holder<Enchantment> enchantment : enchantments.keySet()) {
                    if (enchantments.getLevel(enchantment) != enchantment.value().getMaxLevel()) {
                        return false;
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static ItemStack firstEnchantedTrade(final Villager villager, final boolean bookTrade) {
        for (MerchantOffer offer : villager.getOffers()) {
            if (!offer.getResult()
                    .getOrDefault(enchantmentComponent(bookTrade), ItemEnchantments.EMPTY)
                    .isEmpty()) {
                return offer.getResult().copy();
            }
        }
        throw new AssertionError("Expected a generated enchanted trade result.");
    }

    private static DataComponentType<ItemEnchantments> enchantmentComponent(
            final boolean bookTrade) {
        return bookTrade ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
    }
}
