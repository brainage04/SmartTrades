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

        assertTrue(filters.add(firstPlayer, mendingBook));
        assertFalse(filters.add(firstPlayer, mendingBook));
        assertEquals(List.of(mendingBook), filters.get(firstPlayer));
        assertTrue(filters.get(secondPlayer).isEmpty());
        assertTrue(filters.remove(firstPlayer, mendingBook));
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
        assertTrue(filters.add(firstPlayer, books));
        assertTrue(filters.add(secondPlayer, swords));
        filters.close();

        final PlayerTradeFilters restored = new PlayerTradeFilters();
        restored.load(file);
        assertEquals(List.of(books), restored.get(firstPlayer));
        assertEquals(List.of(swords), restored.get(secondPlayer));
        assertTrue(restored.clear(firstPlayer));
        assertFalse(restored.clear(firstPlayer));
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
        assertTrue(filters.add(player, books));
        filters.close();
        assertEquals("{broken", Files.readString(file));
    }
}
