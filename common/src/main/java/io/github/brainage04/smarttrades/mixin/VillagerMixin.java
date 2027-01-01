package io.github.brainage04.smarttrades.mixin;

import io.github.brainage04.smarttrades.IVillagerTradeReroller;
import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.TradeRerollService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
public abstract class VillagerMixin implements IVillagerTradeReroller {
    @Shadow
    protected abstract void updateTrades(ServerLevel level);

    @Unique private int smarttrades$offerCountBeforeUpdate;

    @Inject(method = "updateTrades", at = @At("HEAD"))
    private void updateTrades$head(final ServerLevel level, final CallbackInfo ci) {
        this.smarttrades$offerCountBeforeUpdate = ((Villager) (Object) this).getOffers().size();
    }

    @Inject(method = "updateTrades", at = @At("TAIL"))
    private void updateTrades$tail(final ServerLevel level, final CallbackInfo ci) {
        SmartTrades.maximizeNewVillagerOffers(
                (Villager) (Object) this, this.smarttrades$offerCountBeforeUpdate);
    }

    @Inject(method = "startTrading", at = @At("TAIL"))
    private void startTrading$tail(final Player player, final CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer) {
            TradeRerollService.hint(serverPlayer, (Villager) (Object) this);
        }
    }

    @Override
    public void smarttrades$rerollTrades(final ServerLevel level) {
        ((Villager) (Object) this).getOffers().clear();
        this.updateTrades(level);
    }
}
