package io.github.brainage04.smarttrades.neoforge;

import io.github.brainage04.smarttrades.platform.ISmartTradesPlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

public final class NeoForgeSmartTradesPlatform implements ISmartTradesPlatform {
    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(
                (ServerStartedEvent event) -> callback.accept(event.getServer()));
    }

    @Override
    public void registerServerStopping(final Consumer<MinecraftServer> callback) {
        NeoForge.EVENT_BUS.addListener(
                (ServerStoppingEvent event) -> callback.accept(event.getServer()));
    }
}
