package io.github.brainage04.smarttrades;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class SmartTradesGameTest {
    @GameTest(maxTicks = 40)
    public void generatedVillagerTradesAreMaxed(final GameTestHelper helper) {
        SmartTradesGameTests.generatedVillagerTradesAreMaxed(helper);
    }

    @GameTest
    public void settingsIndependentlyControlBookAndItemTradeOutputs(final GameTestHelper helper) {
        SmartTradesGameTests.settingsIndependentlyControlBookAndItemTradeOutputs(helper);
    }

    @GameTest
    public void bookTradePriceFollowsTheMaxLevelFormula(final GameTestHelper helper) {
        SmartTradesGameTests.bookTradePriceFollowsTheMaxLevelFormula(helper);
    }

    @GameTest(maxTicks = 40)
    public void generatedBookTradePricesUseTheMaxLevel(final GameTestHelper helper) {
        SmartTradesGameTests.generatedBookTradePricesUseTheMaxLevel(helper);
    }

    @GameTest(maxTicks = 40)
    public void rerollsUntradedVillagersWithoutProtectedOffers(final GameTestHelper helper) {
        SmartTradesGameTests.rerollsUntradedVillagersWithoutProtectedOffers(helper);
    }

    @GameTest
    public void filterCommandsValidateAndIsolatePlayers(final GameTestHelper helper) {
        SmartTradesGameTests.filterCommandsValidateAndIsolatePlayers(helper);
    }

    @GameTest
    public void rejectsIneligibleVillagersAndPreservesEmeralds(final GameTestHelper helper) {
        SmartTradesGameTests.rejectsIneligibleVillagersAndPreservesEmeralds(helper);
    }

    @GameTest
    public void filtersMatchBothEnchantmentComponents(final GameTestHelper helper) {
        SmartTradesGameTests.filtersMatchBothEnchantmentComponents(helper);
    }

    @GameTest
    public void configSettingsControlOnlyNewOffers(final GameTestHelper helper) {
        SmartTradesGameTests.configSettingsControlOnlyNewOffers(helper);
    }

    @GameTest
    public void rerollRecalculatesOpenMerchantResult(final GameTestHelper helper) {
        SmartTradesGameTests.rerollRecalculatesOpenMerchantResult(helper);
    }

    @GameTest
    public void spectatorsCannotReroll(final GameTestHelper helper) {
        SmartTradesGameTests.spectatorsCannotReroll(helper);
    }

    @GameTest
    public void offHandEmeraldsPassThrough(final GameTestHelper helper) {
        SmartTradesGameTests.offHandEmeraldsPassThrough(helper);
    }

    @GameTest
    public void professionsWithoutNoviceTradesAreRejected(final GameTestHelper helper) {
        SmartTradesGameTests.professionsWithoutNoviceTradesAreRejected(helper);
    }

    @GameTest
    public void levelUpMaximizesOnlyTheNewOffers(final GameTestHelper helper) {
        SmartTradesGameTests.levelUpMaximizesOnlyTheNewOffers(helper);
    }

    @GameTest
    public void rerollCommandReachesTheWholeTradingRange(final GameTestHelper helper) {
        SmartTradesGameTests.rerollCommandReachesTheWholeTradingRange(helper);
    }

    @GameTest(maxTicks = 40)
    public void rerollCooldownSpacesRepeatedRerolls(final GameTestHelper helper) {
        SmartTradesGameTests.rerollCooldownSpacesRepeatedRerolls(helper);
    }

    @GameTest
    public void sneakClickOnUnrerollableVillagerOpensTrading(final GameTestHelper helper) {
        SmartTradesGameTests.sneakClickOnUnrerollableVillagerOpensTrading(helper);
    }

    @GameTest
    public void configCommandsChangeSaveAndReloadSettings(final GameTestHelper helper) {
        SmartTradesGameTests.configCommandsChangeSaveAndReloadSettings(helper);
    }

    @GameTest
    public void filtersPersistToTheConfigFileAndReload(final GameTestHelper helper) {
        SmartTradesGameTests.filtersPersistToTheConfigFileAndReload(helper);
    }
}
