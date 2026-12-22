package io.github.brainage04.smarttrades.neoforge;

import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.TradeRerollService;
import net.minecraft.world.InteractionResult;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(SmartTrades.MOD_ID)
public final class SmartTradesNeoForge {
    public SmartTradesNeoForge() {
        SmartTrades.initialize();
        NeoForge.EVENT_BUS.addListener(
                PlayerInteractEvent.EntityInteract.class, SmartTradesNeoForge::onEntityInteract);
    }

    private static void onEntityInteract(final PlayerInteractEvent.EntityInteract event) {
        final InteractionResult result =
                TradeRerollService.interact(event.getEntity(), event.getTarget(), event.getHand());
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
