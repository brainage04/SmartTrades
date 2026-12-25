package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.feedback.AnswerRows;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

public final class TradeRerollService {
    public static final int REROLL_COOLDOWN_TICKS = 10;

    private static final Map<ServerPlayer, Pause> PAUSES = new WeakHashMap<>();

    private TradeRerollService() {}

    /**
     * Until when a player's clicks do nothing: on every villager after a reroll, and after a
     * refusal only on the villager that was refused.
     */
    private record Pause(int endTick, @Nullable UUID refused) {}

    /** Sneaking with an emerald is the reroll gesture. It never opens the trades. */
    public static InteractionResult interact(
            final Player player, final Entity target, final InteractionHand hand) {
        if (!(target instanceof Villager villager)
                || player.isSpectator()
                || !player.isShiftKeyDown()
                || !player.getMainHandItem().is(Items.EMERALD)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Only the server holds the offers and the stored filters, so the client cannot decide
            // and must leave the interaction to the attempt packet it sends.
            return InteractionResult.PASS;
        }
        // A client that expects nothing from the main hand, as on a sleeping villager, sends the
        // other hand too (Minecraft.java:1699-1722).
        if (hand == InteractionHand.MAIN_HAND && !isPaused(serverPlayer, villager)) {
            if (reroll(serverPlayer, villager, true)) {
                pause(serverPlayer, null);
            } else {
                pause(serverPlayer, villager.getUUID());
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * A held use key sends one interaction every 4 ticks (Minecraft.java:1693,1965). It rerolls
     * again after each cooldown, but a refusal is said once for as long as the key stays down.
     */
    private static boolean isPaused(final ServerPlayer player, final Villager villager) {
        if (isCoolingDown(player)) {
            return true;
        }
        final Pause pause = PAUSES.get(player);
        if (pause == null
                || !villager.getUUID().equals(pause.refused())
                || tick(player) >= pause.endTick()) {
            return false;
        }
        pause(player, pause.refused());
        return true;
    }

    private static void pause(final ServerPlayer player, final @Nullable UUID refused) {
        PAUSES.put(player, new Pause(tick(player) + REROLL_COOLDOWN_TICKS, refused));
    }

    private static int tick(final ServerPlayer player) {
        return player.level().getServer().getTickCount();
    }

    public static int rerollTradingVillager(final ServerPlayer player) {
        // AbstractVillager.stillValid (AbstractVillager.java:305) keeps the trading screen open
        // out to the entity interaction range plus 4 blocks, Container.DEFAULT_DISTANCE_BUFFER.
        final double tradingRange =
                player.entityInteractionRange() + Container.DEFAULT_DISTANCE_BUFFER;
        final Optional<Villager> villager =
                player
                        .level()
                        .getEntitiesOfClass(
                                Villager.class,
                                player.getBoundingBox().inflate(tradingRange),
                                candidate -> candidate.stillValid(player))
                        .stream()
                        .findFirst();
        if (villager.isEmpty()) {
            SmartTrades.FEEDBACK.error(
                    player,
                    Component.translatableWithFallback(
                            "smarttrades.reroll.open_screen", "Open a villager's trades first."));
            return 0;
        }
        if (isCoolingDown(player) || !reroll(player, villager.get(), true)) {
            return 0;
        }
        pause(player, null);
        return 1;
    }

    static boolean isCoolingDown(final ServerPlayer player) {
        final Pause pause = PAUSES.get(player);
        return pause != null && pause.refused() == null && tick(player) < pause.endTick();
    }

    /** Rerolls when nothing stands against it. With {@code announce} the player is told either. */
    public static boolean reroll(
            final ServerPlayer player, final Villager villager, final boolean announce) {
        final Component denial = eligibilityFailure(player, villager);
        if (denial != null) {
            if (announce) {
                SmartTrades.FEEDBACK.error(player, denial);
            }
            return false;
        }

        introduce(player);
        final MerchantOffers offers = villager.getOffers();
        final Optional<TradeFilter> protectedBy =
                PlayerTradeFilters.shared().protectedBy(player, offers);
        if (protectedBy.isPresent()) {
            if (announce) {
                final TradeFilter filter = protectedBy.get();
                SmartTrades.FEEDBACK.error(
                        player,
                        Component.translatableWithFallback(
                                "smarttrades.reroll.protected",
                                "Not rerolled: %s is on your keep list.",
                                filter.shortName(player.registryAccess())));
                SmartTrades.FEEDBACK
                        .withoutPrefix()
                        .rows(
                                player,
                                AnswerRows.create()
                                        .links(
                                                List.of(
                                                        AnswerRows.Link.run(
                                                                "Take it off the list",
                                                                "/smarttrades filter remove "
                                                                        + filter.commandArguments(),
                                                                "The next reroll may replace this trade"))));
            }
            return false;
        }

        final List<MerchantOffer> before = List.copyOf(offers);
        ((IVillagerTradeReroller) villager).smarttrades$rerollTrades(player.level());
        if (player.containerMenu instanceof MerchantMenu menu
                && villager.getTradingPlayer() == player) {
            menu.getSlot(0).setChanged();
            player.sendMerchantOffers(
                    menu.containerId,
                    villager.getOffers(),
                    villager.getVillagerData().level(),
                    villager.getVillagerXp(),
                    villager.showProgressBar(),
                    villager.canRestock());
            menu.broadcastChanges();
        }
        if (announce) {
            SmartTrades.FEEDBACK.rows(
                    player,
                    RerollAnswer.of(player.registryAccess(), before, villager.getOffers()));
        }
        return true;
    }

    public static void introduce(final ServerPlayer player) {
        final PlayerTradeFilters filters = PlayerTradeFilters.shared();
        final List<Identifier> defaults = filters.defaults(player);
        if (defaults.isEmpty() || !filters.introduce(player.getUUID())) {
            return;
        }
        SmartTrades.FEEDBACK.rows(
                player,
                AnswerRows.create()
                        .heading(
                                Component.translatableWithFallback(
                                        "smarttrades.intro",
                                        "Your keep list. A book with one of these at its highest level stops a reroll:"))
                        .text(TradeFilter.enchantmentNames(player.registryAccess(), defaults))
                        .row(
                                AnswerRows.Cell.link(
                                        Component.translatableWithFallback(
                                                "smarttrades.intro.change", "Change it"),
                                        "/smarttrades filter ")));
    }

    private static Component eligibilityFailure(
            final ServerPlayer player, final Villager villager) {
        if (villager.getTradingPlayer() != null && villager.getTradingPlayer() != player) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.busy",
                    "Not rerolled: this villager is trading with someone else.");
        }
        if (villager.isBaby()) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.baby", "Not rerolled: baby villagers have no trades.");
        }
        final VillagerData data = villager.getVillagerData();
        if (data.level() != VillagerData.MIN_VILLAGER_LEVEL || villager.getVillagerXp() != 0) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.experienced",
                    "Not rerolled: this villager already has trading experience.");
        }
        if (data.profession().value().getTrades(data.level()) == null) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.no_profession",
                    "Not rerolled: this villager has no job with trades.");
        }
        if (villager.getOffers().stream().anyMatch(offer -> offer.getUses() > 0)) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.used",
                    "Not rerolled: one of its trades has already been used.");
        }
        return null;
    }
}
