package io.github.brainage04.smarttrades;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.github.brainage04.brainagelib.gametest.ChatFit;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.commands.FunctionCommand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CommandBlockEntity;

@SuppressWarnings("UnstableApiUsage")
public final class SmartTradesClientGameTest implements FabricClientGameTest {
    private static final ClientboundCommandsPacket.NodeInspector<Object> NO_COMMAND_DETAILS =
            new ClientboundCommandsPacket.NodeInspector<>() {
                @Override
                public Identifier suggestionId(final ArgumentCommandNode<Object, ?> node) {
                    return null;
                }

                @Override
                public boolean isExecutable(final CommandNode<Object> node) {
                    return false;
                }

                @Override
                public boolean isRestricted(final CommandNode<Object> node) {
                    return false;
                }
            };
    private static final String REROLL_ANYWAY = "To reroll anyway, ";

    /** The scaled width of a 1920x1080 window at GUI scale 3. */
    private static final int GUI_WIDTH = 640;

    /**
     * The hotbar is 182 wide and centred (Hud.java:575), and chat starts at 4
     * (ChatComponent.java:162).
     */
    private static final int LAST_CHAT_LINE_WIDTH = (GUI_WIDTH - 182) / 2 - 4;

    private static final List<String> CONTROL_LABELS = List.of("Reroll trades", "Toggle filter");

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

    @Override
    public void runTest(final ClientGameTestContext context) {
        try (final TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runOnServer(SmartTradesClientGameTest::checkConfigAccess);
            final List<String> help =
                    world.getServer()
                            .computeOnServer(server -> ChatFit.answer(server, "smarttrades help"));
            context.runOnClient(_ -> ChatFit.check(help));
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "SmartTrades visual GameTest",
                server -> {
                    try {
                        server.runOnServer(SmartTradesShowcase::stage);
                        ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                        context.waitTicks(20);
                        SmartTradesShowcase.showMaxBook(context);

                        server.runOnServer(
                                s ->
                                        PlayerTradeFilters.shared()
                                                .clear(s.getPlayerList().getPlayers().getFirst()));
                        server.runOnServer(SmartTradesClientGameTest::openMerchantScreen);
                        context.waitForScreen(MerchantScreen.class);
                        context.waitFor(
                                client ->
                                        client.player.containerMenu instanceof MerchantMenu menu
                                                && !menu.getOffers().isEmpty());
                        SmartTradesShowcase.captionRerollControls(context);
                        assertMerchantControls(
                                context,
                                CONTROL_LABELS,
                                "Expected both SmartTrades controls in the trading screen.");
                        final AtomicBoolean serverState = new AtomicBoolean();
                        context.clickScreenButton("Toggle filter");
                        waitForServerCondition(
                                context,
                                "Filter button must add protection",
                                () -> {
                                    server.runOnServer(
                                            s -> {
                                                final ServerPlayer player =
                                                        s.getPlayerList().getPlayers().getFirst();
                                                serverState.set(
                                                        !PlayerTradeFilters.shared()
                                                                .get(player)
                                                                .isEmpty());
                                            });
                                    return serverState.get();
                                });
                        context.clickScreenButton("Reroll trades");
                        ClientGameTestCommands.awaitChat(context, REROLL_ANYWAY);
                        assertEndsBeforeTheHotbar(
                                context,
                                ClientGameTestCommands.chatLines(context).stream()
                                        .filter(line -> line.startsWith(REROLL_ANYWAY))
                                        .findFirst()
                                        .orElseThrow());
                        assertEndsBeforeTheHotbar(
                                context,
                                context.computeOnClient(
                                        _ ->
                                                I18n.get(
                                                        "smarttrades.intro.change",
                                                        "/smarttrades filter")));
                        context.clickScreenButton("Toggle filter");
                        waitForServerCondition(
                                context,
                                "Filter button must remove protection",
                                () -> {
                                    server.runOnServer(
                                            s ->
                                                    serverState.set(
                                                            PlayerTradeFilters.shared()
                                                                    .get(
                                                                            s.getPlayerList()
                                                                                    .getPlayers()
                                                                                    .getFirst())
                                                                    .isEmpty()));
                                    return serverState.get();
                                });
                        server.runOnServer(
                                s -> {
                                    if (librarian(s).getOffers().size() != 1) {
                                        throw new AssertionError(
                                                "Protected button reroll must preserve offers.");
                                    }
                                });
                        context.clickScreenButton("Reroll trades");
                        context.waitFor(
                                client ->
                                        client.player.containerMenu instanceof MerchantMenu menu
                                                && menu.getOffers().size() > 1);
                        ClientGameTestCommands.awaitChat(
                                context, "[SmartTrades] Villager trades rerolled.");
                        server.runOnServer(
                                s -> {
                                    if (librarian(s).getOffers().size() <= 1) {
                                        throw new AssertionError(
                                                "Reroll button must replace server offers.");
                                    }
                                });

                        SmartTradesShowcase.showMaxEquipment(context);

                        final Runnable openOnServer =
                                () ->
                                        server.runOnServer(
                                                SmartTradesClientGameTest::openMerchantScreen);
                        sendCommandTree(context, commandTree("reroll"));
                        reopenMerchantScreen(context, openOnServer);
                        assertMerchantControls(
                                context,
                                List.of("Reroll trades"),
                                "Without filter toggle in the command tree, only Reroll trades"
                                        + " must be shown.");

                        sendCommandTree(context, commandTree("filter", "toggle"));
                        reopenMerchantScreen(context, openOnServer);
                        assertMerchantControls(
                                context,
                                List.of("Toggle filter"),
                                "Without reroll in the command tree, only Toggle filter must be"
                                        + " shown.");

                        sendCommandTree(context, commandTree("reroll"));
                        context.waitTick();
                        assertMerchantControls(
                                context,
                                List.of("Reroll trades"),
                                "The controls must follow a permission change while trading.");
                        sendCommandTree(context, new RootCommandNode<>());
                        reopenMerchantScreen(context, openOnServer);
                        assertMerchantControls(
                                context,
                                List.of(),
                                "A server without the smarttrades command must not get"
                                        + " the trading-screen controls.");
                    } finally {
                        server.runOnServer(SmartTradesShowcase::cleanup);
                    }
                });
    }

    /** The lowest chat line is as high as the armour bar, which hides the end of a longer line. */
    private static void assertEndsBeforeTheHotbar(
            final ClientGameTestContext context, final String line) {
        final int width = context.computeOnClient(client -> client.font.width(line));
        if (width > LAST_CHAT_LINE_WIDTH) {
            throw new AssertionError("The armour bar hides the end of: " + line);
        }
    }

    private static Villager librarian(final MinecraftServer server) {
        return (Villager) server.overworld().getEntity(SmartTradesShowcase.librarianId());
    }

    private static void waitForServerCondition(
            final ClientGameTestContext context,
            final String message,
            final BooleanSupplier condition) {
        for (int tick = 0; tick < 100; tick++) {
            if (condition.getAsBoolean()) {
                return;
            }
            context.waitTick();
        }
        throw new AssertionError(message);
    }

    private static void openMerchantScreen(final MinecraftServer server) {
        final ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
        player.closeContainer();
        final Villager librarian = librarian(server);
        final MerchantOffers offers = new MerchantOffers();
        offers.add(
                new MerchantOffer(
                        new ItemCost(Items.EMERALD),
                        player.getInventory().getItem(0).copy(),
                        1,
                        1,
                        0.0F));
        librarian.setOffers(offers);
        librarian.setTradingPlayer(player);
        librarian.openTradingScreen(player, librarian.getDisplayName(), 1);
    }

    private static RootCommandNode<Object> commandTree(final String... path) {
        LiteralArgumentBuilder<Object> node = LiteralArgumentBuilder.literal(path[path.length - 1]);
        for (int i = path.length - 2; i >= 0; i--) {
            node = LiteralArgumentBuilder.literal(path[i]).then(node);
        }
        final RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(LiteralArgumentBuilder.literal("smarttrades").then(node).build());
        return root;
    }

    private static void sendCommandTree(
            final ClientGameTestContext context, final RootCommandNode<Object> root) {
        context.runOnClient(
                client ->
                        client.getConnection()
                                .handleCommands(
                                        new ClientboundCommandsPacket(root, NO_COMMAND_DETAILS)));
    }

    // The previous trading screen is still open, so waiting for any MerchantScreen could match it
    // and see buttons built from the previous command tree.
    private static void reopenMerchantScreen(
            final ClientGameTestContext context, final Runnable openOnServer) {
        final Screen previous = context.computeOnClient(client -> client.gui.screen());
        openOnServer.run();
        context.waitFor(
                client ->
                        client.gui.screen() instanceof MerchantScreen
                                && client.gui.screen() != previous);
    }

    private static void assertMerchantControls(
            final ClientGameTestContext context,
            final List<String> expected,
            final String message) {
        context.runOnClient(
                client -> {
                    final List<String> controls =
                            merchantButtonLabels(client).stream()
                                    .filter(CONTROL_LABELS::contains)
                                    .toList();
                    if (!controls.equals(expected)) {
                        throw new AssertionError(message + " Shown: " + controls);
                    }
                });
    }

    private static List<String> merchantButtonLabels(final Minecraft client) {
        if (!(client.gui.screen() instanceof MerchantScreen screen)) {
            throw new AssertionError("Expected the villager trading screen to be open.");
        }
        return screen.children().stream()
                .filter(Button.class::isInstance)
                .map(Button.class::cast)
                .filter(button -> button.visible)
                .map(button -> button.getMessage().getString())
                .toList();
    }
}
