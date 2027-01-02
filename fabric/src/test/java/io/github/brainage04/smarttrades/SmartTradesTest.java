package io.github.brainage04.smarttrades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmartTradesTest {
    @TempDir Path directory;

    @BeforeAll
    static void bootstrapMinecraft() throws ClassNotFoundException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void loadConfig() {
        SmartTradesConfigManager.initialize(this.directory);
    }

    @Test
    void removedDefaultsAndTheIntroductionSurviveAReload() {
        final Path file = this.directory.resolve(PlayerTradeFilters.FILE_NAME);
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        filters.load(file);
        final UUID player = new UUID(0, 1);
        final TradeFilter mendingBook =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK),
                        Optional.of(Identifier.withDefaultNamespace("mending")));
        assertTrue(filters.firstHint(player));
        assertTrue(filters.introduce(player));
        assertTrue(filters.remove(player, mendingBook).changed());

        final PlayerTradeFilters restored = new PlayerTradeFilters();
        restored.load(file);
        assertFalse(restored.firstHint(player));
        assertFalse(restored.introduce(player));
        assertFalse(restored.remove(player, mendingBook).changed());
        assertTrue(restored.remove(new UUID(0, 2), mendingBook).changed());
    }

    @Test
    void keepsTradeFiltersIsolatedPerPlayer() {
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        final TradeFilter mendingBook =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK),
                        Optional.of(SmartTrades.of("mending")));
        final UUID firstPlayer = UUID.randomUUID();
        final UUID secondPlayer = UUID.randomUUID();

        assertTrue(filters.add(firstPlayer, mendingBook).changed());
        assertFalse(filters.add(firstPlayer, mendingBook).changed());
        assertEquals(List.of(mendingBook), filters.get(firstPlayer));
        assertTrue(filters.get(secondPlayer).isEmpty());
        assertTrue(filters.remove(firstPlayer, mendingBook).changed());
        assertTrue(filters.get(firstPlayer).isEmpty());
    }

    @Test
    void savedFiltersReloadWithoutSharingPlayerLists() {
        final Path file = this.directory.resolve(PlayerTradeFilters.FILE_NAME);
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        filters.load(file);
        final UUID firstPlayer = new UUID(0, 1);
        final UUID secondPlayer = new UUID(0, 2);
        final TradeFilter books =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK),
                        Optional.of(SmartTrades.of("mending")));
        final TradeFilter swords =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.DIAMOND_SWORD), Optional.empty());
        assertTrue(filters.add(firstPlayer, books).changed());
        assertTrue(filters.add(secondPlayer, swords).changed());
        filters.close();

        final PlayerTradeFilters restored = new PlayerTradeFilters();
        restored.load(file);
        assertEquals(List.of(books), restored.get(firstPlayer));
        assertEquals(List.of(swords), restored.get(secondPlayer));
        assertTrue(restored.clear(firstPlayer, List.of()).changed());
        assertFalse(restored.clear(firstPlayer, List.of()).changed());
        assertEquals(List.of(swords), restored.get(secondPlayer));
    }

    @Test
    void aWrappedTradeRowFitsItsWholeLineBeforeBreakingAgain() {
        final Component name = Component.literal("Trade 1/1");
        final String first = "a".repeat(10);
        // 156 + space + 160 pixels fills the 320 pixel line after the wrap.
        final String second = "a".repeat(26);
        final String third = "a".repeat(26) + "I";
        final Component row =
                RerollAnswer.inLines(
                        name,
                        List.of(
                                List.of(Component.literal(first)),
                                List.of(Component.literal(second), Component.literal(third))));
        assertEquals(first + "\n" + second + " " + third, row.getString());
    }

    @Test
    void loadingDropsInvalidEntriesAndKeepsValidOnes() throws IOException {
        final Path file = this.directory.resolve(PlayerTradeFilters.FILE_NAME);
        final UUID validPlayer = new UUID(0, 1);
        Files.writeString(
                file,
                """
                {"schemaVersion":1,"players":{
                  "%s":{"filters":[
                    {"item":"minecraft:enchanted_book"},
                    {"item":"enchanted_book"},
                    {"item":"Not An Id"},
                    {"enchantment":"minecraft:mending"},
                    null]},
                  "not-a-uuid":{"filters":[{"item":"minecraft:book"}]}}}
                """
                        .formatted(validPlayer));
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        filters.load(file);
        assertEquals(
                List.of(
                        new TradeFilter(
                                BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK),
                                Optional.empty())),
                filters.get(validPlayer));
        assertTrue(filters.remove(validPlayer, filters.get(validPlayer).getFirst()).changed());
        assertTrue(filters.get(validPlayer).isEmpty());
    }

    @Test
    void unreadableFilterFileIsNotOverwritten() throws IOException {
        final Path file = this.directory.resolve(PlayerTradeFilters.FILE_NAME);
        Files.writeString(file, "{broken");
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        filters.load(file);
        final UUID player = new UUID(0, 1);
        final TradeFilter books =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK), Optional.empty());
        final PlayerTradeFilters.Change change = filters.add(player, books);
        assertTrue(change.changed());
        assertFalse(change.saved());
        assertEquals(List.of(books), filters.get(player));
        filters.close();
        assertEquals("{broken", Files.readString(file));
    }

    @Test
    void reloadReplacesFiltersOnlyWhenTheFileLoads() throws IOException {
        final Path file = this.directory.resolve(PlayerTradeFilters.FILE_NAME);
        final PlayerTradeFilters filters = new PlayerTradeFilters();
        assertEquals(PlayerTradeFilters.EnumReload.FAILED, filters.reload());
        filters.load(file);
        final UUID player = new UUID(0, 1);
        final TradeFilter books =
                new TradeFilter(
                        BuiltInRegistries.ITEM.getKey(Items.ENCHANTED_BOOK), Optional.empty());
        assertTrue(filters.add(player, books).saved());

        Files.writeString(file, "{broken");
        assertEquals(PlayerTradeFilters.EnumReload.FAILED, filters.reload());
        assertEquals(List.of(books), filters.get(player));
        final PlayerTradeFilters.Change change =
                filters.add(
                        player,
                        new TradeFilter(
                                BuiltInRegistries.ITEM.getKey(Items.BOOK), Optional.empty()));
        assertTrue(change.changed());
        assertFalse(change.saved());
        filters.close();
        assertEquals("{broken", Files.readString(file));

        Files.writeString(
                file,
                "{\"schemaVersion\":1,\"players\":{\"%s\":{\"filters\":[{\"item\":\"minecraft:book\"}]}}}"
                        .formatted(player));
        assertEquals(PlayerTradeFilters.EnumReload.RELOADED, filters.reload());
        assertEquals(
                List.of(
                        new TradeFilter(
                                BuiltInRegistries.ITEM.getKey(Items.BOOK), Optional.empty())),
                filters.get(player));
        assertTrue(filters.add(player, books).saved());

        Files.delete(file);
        assertEquals(PlayerTradeFilters.EnumReload.RECREATED, filters.reload());
        assertTrue(filters.get(player).isEmpty());
        assertTrue(Files.exists(file));
    }
}
