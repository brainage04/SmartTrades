package io.github.brainage04.smarttrades.forge;

import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.TradeRerollService;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;

@Mod(SmartTrades.MOD_ID)
public final class SmartTradesForge {
    public SmartTradesForge() {
        SmartTrades.initialize();
        PlayerInteractEvent.EntityInteractSpecific.BUS.addListener(
                SmartTradesForge::onEntityInteract);
    }

    private static boolean onEntityInteract(
            final PlayerInteractEvent.EntityInteractSpecific event) {
        final InteractionResult result =
                TradeRerollService.interact(event.getEntity(), event.getTarget(), event.getHand());
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            return true;
        }
        return false;
    }
}
