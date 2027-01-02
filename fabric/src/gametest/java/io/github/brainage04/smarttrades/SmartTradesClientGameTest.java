package io.github.brainage04.smarttrades;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.brainage04.brainagelib.gametest.ChatFit;
import io.github.brainage04.brainagelib.gametest.CommandAnswers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.GameTestRecorderEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.ParseContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FunctionCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

@SuppressWarnings("UnstableApiUsage")
public final class SmartTradesClientGameTest implements FabricClientGameTest {
    /** The scaled width of a 1920x1080 window at GUI scale 3. */
    private static final int GUI_WIDTH = 640;

    /**
     * The lowest chat line is as high as the armor bar. The hotbar is 182 wide and centered
     * (Hud.java:575), and chat starts at 4 (ChatComponent.java:162).
     */
    private static final int LAST_CHAT_LINE_WIDTH = (GUI_WIDTH - 182) / 2 - 4;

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
        final CommandSourceStack compilation =
                new CommandSourceStack(
                        CommandSource.NULL,
                        Vec3.ZERO,
                        Vec2.ZERO,
                        null,
                        LevelBasedPermissionSet.OWNER,
                        Component.empty(),
                        null);
        boolean compilationRejected = false;
        try {
            server.getCommands()
                    .parseBox()
                    .parse(
                            "smarttrades config status",
                            ParseContext.of(server.createCommandSourceStack()))
                    .unpack()
                    .executeAll(compilation, (context, success, result) -> {});
        } catch (final CommandSyntaxException expected) {
            compilationRejected = true;
        }
        if (!compilationRejected) {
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
            CommandAnswers.execute(source, "smarttrades config status");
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
            // Thrown here, because a trace of the client thread doesn't name this test.
            final List<String> wrong =
                    context.computeOnClient(SmartTradesClientGameTest::wrongWidths);
            if (!wrong.isEmpty()) {
                throw new AssertionError(String.join(", ", wrong));
            }
        }
    }

    private static List<String> wrongWidths(final Minecraft client) {
        final List<String> wrong = new ArrayList<>();
        for (char letter = ' '; letter <= '~'; letter++) {
            final String text = String.valueOf(letter);
            if (RerollAnswer.width(text) < client.font.width(text)) {
                wrong.add("the reroll answer takes this letter for narrower: " + text);
            }
        }
        if (RerollAnswer.width("\u2192") < client.font.width("\u2192")) {
            wrong.add("the reroll answer takes the arrow for narrower than it is");
        }
        final int longestName =
                client.level
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .listElements()
                        .mapToInt(
                                enchantment -> client.font.width(enchantment.value().description()))
                        .max()
                        .orElseThrow();
        for (final int width :
                List.of(
                        client.font.width("[Take it off the list]"),
                        client.font.width("Change it: /smarttrades filter"),
                        client.font.width("[Keep ]") + longestName)) {
            if (width > LAST_CHAT_LINE_WIDTH) {
                wrong.add("the armor bar hides the end of a line " + width + " wide");
            }
        }
        return wrong;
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
