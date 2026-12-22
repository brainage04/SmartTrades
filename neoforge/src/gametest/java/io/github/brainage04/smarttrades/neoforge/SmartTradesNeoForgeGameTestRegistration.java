package io.github.brainage04.smarttrades.neoforge;

import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.SmartTradesGameTests;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Each function needs a matching {@code data/<mod_id>/test_instance/<name>.json} in this source
 * set's resources.
 */
@EventBusSubscriber(modid = SmartTrades.MOD_ID)
public final class SmartTradesNeoForgeGameTestRegistration {
    private SmartTradesNeoForgeGameTestRegistration() {}

    @SubscribeEvent
    public static void registerTestFunctions(final RegisterEvent event) {
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                Identifier.fromNamespaceAndPath(
                        SmartTrades.MOD_ID, "generated_villager_trades_are_maxed"),
                () -> SmartTradesGameTests::generatedVillagerTradesAreMaxed);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("book_trade_price_follows_the_max_level_formula"),
                () -> SmartTradesGameTests::bookTradePriceFollowsTheMaxLevelFormula);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("generated_book_trade_prices_use_the_max_level"),
                () -> SmartTradesGameTests::generatedBookTradePricesUseTheMaxLevel);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                Identifier.fromNamespaceAndPath(
                        SmartTrades.MOD_ID, "settings_independently_control_trade_outputs"),
                () -> SmartTradesGameTests::settingsIndependentlyControlBookAndItemTradeOutputs);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                Identifier.fromNamespaceAndPath(
                        SmartTrades.MOD_ID, "rerolls_untraded_villagers_without_protected_offers"),
                () -> SmartTradesGameTests::rerollsUntradedVillagersWithoutProtectedOffers);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("filter_commands_validate_and_isolate_players"),
                () -> SmartTradesGameTests::filterCommandsValidateAndIsolatePlayers);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("rejects_ineligible_villagers_and_preserves_emeralds"),
                () -> SmartTradesGameTests::rejectsIneligibleVillagersAndPreservesEmeralds);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("filters_match_both_enchantment_components"),
                () -> SmartTradesGameTests::filtersMatchBothEnchantmentComponents);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("config_settings_control_only_new_offers"),
                () -> SmartTradesGameTests::configSettingsControlOnlyNewOffers);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("reroll_recalculates_open_merchant_result"),
                () -> SmartTradesGameTests::rerollRecalculatesOpenMerchantResult);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("spectators_cannot_reroll"),
                () -> SmartTradesGameTests::spectatorsCannotReroll);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("off_hand_emeralds_pass_through"),
                () -> SmartTradesGameTests::offHandEmeraldsPassThrough);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("professions_without_novice_trades_are_rejected"),
                () -> SmartTradesGameTests::professionsWithoutNoviceTradesAreRejected);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("level_up_maximizes_only_the_new_offers"),
                () -> SmartTradesGameTests::levelUpMaximizesOnlyTheNewOffers);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("reroll_command_reaches_the_whole_trading_range"),
                () -> SmartTradesGameTests::rerollCommandReachesTheWholeTradingRange);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("reroll_cooldown_spaces_repeated_rerolls"),
                () -> SmartTradesGameTests::rerollCooldownSpacesRepeatedRerolls);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("sneak_click_on_unrerollable_villager_opens_trading"),
                () -> SmartTradesGameTests::sneakClickOnUnrerollableVillagerOpensTrading);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("filters_persist_to_the_config_file_and_reload"),
                () -> SmartTradesGameTests::filtersPersistToTheConfigFileAndReload);
        event.register(
                BuiltInRegistries.TEST_FUNCTION.key(),
                SmartTrades.of("config_commands_change_save_and_reload_settings"),
                () -> SmartTradesGameTests::configCommandsChangeSaveAndReloadSettings);
    }
}
