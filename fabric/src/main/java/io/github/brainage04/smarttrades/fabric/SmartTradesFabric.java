package io.github.brainage04.smarttrades.fabric;

import io.github.brainage04.smarttrades.SmartTrades;
import io.github.brainage04.smarttrades.TradeRerollService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;

public final class SmartTradesFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        SmartTrades.initialize();
        UseEntityCallback.EVENT.register(
                (player, world, hand, entity, hitResult) ->
                        TradeRerollService.interact(player, entity, hand));
    }
}
