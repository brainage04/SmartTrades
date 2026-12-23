package io.github.brainage04.smarttrades;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.item.trading.MerchantOffers;

public final class TradeRerollService {
    public static final int REROLL_COOLDOWN_TICKS = 10;

    private static final Map<ServerPlayer, Integer> COOLDOWN_END_TICKS = new WeakHashMap<>();

    private TradeRerollService() {}

    public static InteractionResult interact(
            final Player player, final Entity target, final InteractionHand hand) {
        if (!(target instanceof Villager villager)
                || player.isSpectator()
                || hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !player.getMainHandItem().is(Items.EMERALD)) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // Only the server holds the offers and the stored filters, so the client cannot decide
            // and must leave the interaction to the attempt packet it sends.
            return InteractionResult.PASS;
        }
        if (coolingDown(serverPlayer)) {
            // A held use key sends one interaction every 4 ticks (Minecraft.java:1693,1965), so
            // without this the sneak-click would reroll once and then open the screen 4 ticks
            // later. The cooldown consumes the gesture, as it did before trading opened here.
            return InteractionResult.SUCCESS;
        }
        // A refusal still sends its reason, as it did before the refusal earned a trading screen.
        if (reroll(serverPlayer, villager, true)) {
            finishReroll(serverPlayer);
        } else {
            openTrading(serverPlayer, villager, hand);
        }
        return InteractionResult.SUCCESS;
    }

    private static void openTrading(
            final ServerPlayer player, final Villager villager, final InteractionHand hand) {
        // NeoForge will not trade while the player is sneaking: its Villager.mobInteract returns
        // the Mob result, which opens nothing, when Player.isSecondaryUseActive is true (the
        // isSecondaryUseActive branch its patches add to Villager.mobInteract). Clearing the flag
        // for this call opens trading through vanilla's own guards and screen on both loaders. The
        // villager's interact never posts NeoForge's PlayerInteractEvent, so this cannot re-enter
        // the mod.
        final boolean sneaking = player.isShiftKeyDown();
        player.setShiftKeyDown(false);
        try {
            villager.interact(player, hand, villager.position());
        } finally {
            player.setShiftKeyDown(sneaking);
        }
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
                            "smarttrades.reroll.open_screen",
                            "Open a villager trading screen before using this reroll command."));
            return 0;
        }
        if (coolingDown(player) || !reroll(player, villager.get(), true)) {
            return 0;
        }
        finishReroll(player);
        return 1;
    }

    private static boolean coolingDown(final ServerPlayer player) {
        final Integer cooldownEnd = COOLDOWN_END_TICKS.get(player);
        return cooldownEnd != null && player.level().getServer().getTickCount() < cooldownEnd;
    }

    private static void finishReroll(final ServerPlayer player) {
        COOLDOWN_END_TICKS.put(
                player, player.level().getServer().getTickCount() + REROLL_COOLDOWN_TICKS);
        SmartTrades.FEEDBACK.success(
                player,
                Component.translatableWithFallback(
                        "smarttrades.reroll.success", "Villager trades rerolled."));
    }

    public static boolean reroll(
            final ServerPlayer player, final Villager villager, final boolean announceDenial) {
        final Component denial = eligibilityFailure(player, villager);
        if (denial != null) {
            if (announceDenial) {
                SmartTrades.FEEDBACK.error(player, denial);
            }
            return false;
        }

        introduce(player);
        final MerchantOffers offers = villager.getOffers();
        final Optional<TradeFilter> protectedBy =
                PlayerTradeFilters.shared().protectedBy(player, offers);
        if (protectedBy.isPresent()) {
            if (announceDenial) {
                SmartTrades.FEEDBACK.error(
                        player,
                        Component.translatableWithFallback(
                                "smarttrades.reroll.protected",
                                "Reroll blocked: this villager offers your protected trade: %s.",
                                protectedBy.get().description(player.registryAccess())));
                final String command =
                        "/smarttrades filter remove " + protectedBy.get().commandArguments();
                player.sendSystemMessage(
                        Component.translatableWithFallback(
                                        "smarttrades.reroll.anyway",
                                        "To reroll it anyway, %s first.",
                                        clickable(
                                                Component.translatableWithFallback(
                                                        "smarttrades.reroll.unprotect",
                                                        "[remove this protection]"),
                                                command,
                                                new ClickEvent.RunCommand(command)))
                                .withStyle(ChatFormatting.RED));
            }
            return false;
        }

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
        return true;
    }

    /** Tells a player once, on their first trade or reroll, what is protected from the start. */
    public static void introduce(final ServerPlayer player) {
        final PlayerTradeFilters filters = PlayerTradeFilters.shared();
        final List<Identifier> defaults = filters.defaults(player);
        if (defaults.isEmpty() || !filters.introduce(player.getUUID())) {
            return;
        }
        SmartTrades.FEEDBACK.neutral(
                player,
                Component.translatableWithFallback(
                        "smarttrades.intro",
                        "Here are the enchantments that stop accidental rerolls when a villager offers them:"));
        player.sendSystemMessage(
                Component.empty()
                        .append(TradeFilter.enchantmentNames(player.registryAccess(), defaults))
                        .withStyle(ChatFormatting.YELLOW));
        final String command = "/smarttrades filter";
        player.sendSystemMessage(
                Component.translatableWithFallback(
                                "smarttrades.intro.change",
                                "Change your own list with %s.",
                                clickable(
                                        Component.literal(command),
                                        command + " <add|remove> <item> [enchantment]",
                                        new ClickEvent.SuggestCommand(command + " ")))
                        .withStyle(ChatFormatting.YELLOW));
    }

    private static Component clickable(
            final MutableComponent label, final String hover, final ClickEvent click) {
        return label.withStyle(
                style ->
                        style.withUnderlined(true)
                                .withClickEvent(click)
                                .withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
    }

    private static Component eligibilityFailure(
            final ServerPlayer player, final Villager villager) {
        if (villager.getTradingPlayer() != null && villager.getTradingPlayer() != player) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.busy",
                    "This villager is currently trading with another player.");
        }
        if (villager.isBaby()) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.baby", "Baby villagers do not have trades to reroll.");
        }
        final VillagerData data = villager.getVillagerData();
        if (data.level() != VillagerData.MIN_VILLAGER_LEVEL || villager.getVillagerXp() != 0) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.experienced",
                    "Only novice villagers with no trade experience can be rerolled.");
        }
        if (data.profession().value().getTrades(data.level()) == null) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.no_profession",
                    "This villager needs a trading profession before its trades can be rerolled.");
        }
        if (villager.getOffers().stream().anyMatch(offer -> offer.getUses() > 0)) {
            return Component.translatableWithFallback(
                    "smarttrades.reroll.used",
                    "This villager is locked because one of its trades has already been used.");
        }
        return null;
    }
}
