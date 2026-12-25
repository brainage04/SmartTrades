package io.github.brainage04.smarttrades;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.gametest.ChatFit;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FunctionCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;

@SuppressWarnings("UnstableApiUsage")
public final class SmartTradesClientGameTest implements FabricClientGameTest {
    private static void checkConfigAccess(final MinecraftServer server) {
        server.getWorldData().setAllowCommands(false);
        final ServerPlayer owner = server.getPlayerList().getPlayers().getFirst();
        final ServerPlayer guest =
                new ServerPlayer(
                        server,
                        owner.level(),
                        new GameProfile(UUID.randomUUID(), "LanGuest"),
                        owner.clientInformation());
        // A reply to the guest needs somewhere to go.
        guest.connection = owner.connection;
        final CommandSourceStack block =
                new CommandBlockEntity(BlockPos.ZERO, Blocks.COMMAND_BLOCK.defaultBlockState())
                        .getCommandBlock()
                        .createCommandSourceStack(owner.level(), CommandSource.NULL);
        checkConfig(owner.createCommandSourceStack(), true, "owner with cheats off");
        checkConfig(guest.createCommandSourceStack(), false, "LAN guest");
        checkConfig(block, false, "command block");
        checkConfig(block.withEntity(owner), false, "command block executing as owner");
        checkConfig(server.getFunctions().getGameLoopSender().withEntity(owner), false, "function");
        checkConfig(
                FunctionCommand.modifySenderForExecution(owner.createCommandSourceStack()),
                false,
                "function called by owner");
        if (!server.getCommands()
                .getDispatcher()
                .parse(
                        "smarttrades config status",
                        Commands.createCompilationContext(LevelBasedPermissionSet.OWNER))
                .getReader()
                .canRead()) {
            throw new AssertionError("A function compiled at level 4 could use config");
        }
        checkConfig(
                guest.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER),
                true,
                "level 2 operator");
        checkConfig(
                guest.createCommandSourceStack().withPermission(LevelBasedPermissionSet.MODERATOR),
                false,
                "level 1 player");
        checkConfig(server.createCommandSourceStack(), true, "console");
    }

    private static void checkConfig(
            final CommandSourceStack source, final boolean allowed, final String role) {
        try {
            source.getServer()
                    .getCommands()
                    .getDispatcher()
                    .execute("smarttrades config status", source);
            if (!allowed) {
                throw new AssertionError(role + " could use config");
            }
        } catch (final CommandSyntaxException denied) {
            if (allowed) {
                throw new AssertionError(role + " could not use config", denied);
            }
        }
    }

    private static void checkInSinglePlayer(final ClientGameTestContext context) {
        try (final TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runOnServer(SmartTradesClientGameTest::checkConfigAccess);
            final List<String> help =
                    world.getServer()
                            .computeOnServer(server -> ChatFit.answer(server, "smarttrades help"));
            context.runOnClient(_ -> ChatFit.check(help));
        }
    }

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (!GameTestRecorderEnvironment.isFilm()) {
            checkInSinglePlayer(context);
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                SmartTradesShowcase.serverProperties(ClientGameTestServers.flatServerProperties()),
                "SmartTrades visual GameTest",
                server -> server.runOnServer(SmartTradesShowcase::buildStage),
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    context.waitTicks(20);
                    SmartTradesShowcase.film(context, server);
                });
    }
}
