package io.github.brainage04.smarttrades.platform;

import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;

public interface ISmartTradesPlatform {
    Path configDirectory();

    void registerServerStarted(Consumer<MinecraftServer> callback);

    void registerServerStopping(Consumer<MinecraftServer> callback);
}
