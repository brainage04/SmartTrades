package io.github.brainage04.smarttrades;

import net.minecraft.server.level.ServerLevel;

/** Implemented on villagers by each loader's mixin. */
public interface IVillagerTradeReroller {
    void smarttrades$rerollTrades(ServerLevel level);
}
