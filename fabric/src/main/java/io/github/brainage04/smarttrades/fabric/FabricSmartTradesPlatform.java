package io.github.brainage04.smarttrades.fabric;

import io.github.brainage04.smarttrades.platform.ISmartTradesPlatform;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;

public final class FabricSmartTradesPlatform implements ISmartTradesPlatform {
    public static final FabricSmartTradesPlatform INSTANCE = new FabricSmartTradesPlatform();

    private FabricSmartTradesPlatform() {}

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void registerServerStarted(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STARTED.register(callback::accept);
    }

    @Override
    public void registerServerStopping(final Consumer<MinecraftServer> callback) {
        ServerLifecycleEvents.SERVER_STOPPING.register(callback::accept);
    }
}
