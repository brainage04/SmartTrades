package io.github.brainage04.smarttrades.mixin;

import io.github.brainage04.smarttrades.SmartTrades;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantWithLevelsFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prices an item trade for the levels that {@link SmartTrades#maximizeNewVillagerOffers} gives it.
 * Only here is the enchantments' share of the price known: VillagerTrade.java:109-122 takes it off
 * the item and adds it to the trade's own price. A wandering trader's items keep their levels, so
 * they keep their price.
 */
@Mixin(EnchantWithLevelsFunction.class)
public abstract class EnchantWithLevelsFunctionMixin {
    @Inject(method = "run", at = @At("RETURN"))
    private void run$return(
            final ItemStack itemStack,
            final LootContext context,
            final CallbackInfoReturnable<ItemStack> cir) {
        final ItemStack result = cir.getReturnValue();
        final Integer cost = result.get(DataComponents.ADDITIONAL_TRADE_COST);
        if (cost != null
                && context.getOptional(LootContextParams.THIS_ENTITY) instanceof Villager) {
            result.set(
                    DataComponents.ADDITIONAL_TRADE_COST, SmartTrades.itemTradeCost(result, cost));
        }
    }
}
