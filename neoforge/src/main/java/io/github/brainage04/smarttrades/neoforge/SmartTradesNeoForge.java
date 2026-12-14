package io.github.brainage04.smarttrades.neoforge;

import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.SmartTradesCommands;
import io.github.brainage04.smarttrades.TradeRerollService;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(SmartTrades.MOD_ID)
public final class SmartTradesNeoForge {
    public SmartTradesNeoForge(final IEventBus modEventBus) {
        SmartTrades.initialize(new NeoForgeSmartTradesPlatform());
        NeoForge.EVENT_BUS.addListener(
                (RegisterCommandsEvent event) ->
                        SmartTradesCommands.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(this::onEntityInteract);
    }

    private void onEntityInteract(final PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        final InteractionResult result =
                TradeRerollService.interact(event.getEntity(), event.getTarget(), event.getHand());
        if (result.consumesAction()) {
            event.setCancellationResult(result);
            event.setCanceled(true);
        }
    }
}
