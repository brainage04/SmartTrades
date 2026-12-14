package io.github.brainage04.smarttrades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmartTradesTest {
    @TempDir Path directory;

    @BeforeAll
    static void bootstrapMinecraft() throws ClassNotFoundException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void formatsTradeModificationLog() {
        assertEquals(
                "Modified enchants for Trade 2 with Novice Librarian Villager - minecraft:sharpness 1 -> minecraft:sharpness 5",
                SmartTrades.buildTradeModificationLog(
                        new SmartTrades.TradeContext(VillagerProfession.LIBRARIAN, 1, 2),
                        List.of(new SmartTrades.EnchantmentChange("minecraft:sharpness", 1, 5))));
    }

    @Test
    void formatsProfessionIdsWithEmptyWords() {
        final ResourceKey<VillagerProfession> profession =
                ResourceKey.create(
                        Registries.VILLAGER_PROFESSION, Identifier.parse("test:_odd__name"));
        assertEquals(
                "Modified enchants for Trade 1 with Novice Odd Name Villager - minecraft:sharpness 1 -> minecraft:sharpness 5",
                SmartTrades.buildTradeModificationLog(
                        new SmartTrades.TradeContext(profession, 1, 1),
                        List.of(new SmartTrades.EnchantmentChange("minecraft:sharpness", 1, 5))));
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
        assertTrue(restored.clear(firstPlayer).changed());
        assertFalse(restored.clear(firstPlayer).changed());
        assertEquals(List.of(swords), restored.get(secondPlayer));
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
                    {"item":"minecraft:enchanted_book"},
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
