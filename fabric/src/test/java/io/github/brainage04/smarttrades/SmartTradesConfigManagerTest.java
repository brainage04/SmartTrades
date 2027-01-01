package io.github.brainage04.smarttrades;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.brainage04.smarttrades.config.EnumSmartTradesSetting;
import io.github.brainage04.smarttrades.config.SmartTradesConfig;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmartTradesConfigManagerTest {
    @TempDir Path directory;

    private Path file() {
        return this.directory.resolve(SmartTradesConfigManager.FILE_NAME);
    }

    private JsonObject written() throws IOException {
        return JsonParser.parseString(Files.readString(this.file())).getAsJsonObject();
    }

    @Test
    void aMissingFileIsCreatedWithEveryDefault() throws IOException {
        SmartTradesConfigManager.initialize(this.directory);
        final SmartTradesConfig config = SmartTradesConfigManager.config();
        assertTrue(config.maxEnchantedBookTrades());
        assertTrue(config.maxEnchantedItemTrades());
        final JsonObject document = this.written();
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            assertEquals(
                    setting != EnumSmartTradesSetting.RAISE_ENCHANTED_ITEM_PRICES,
                    document.get(setting.key()).getAsBoolean(),
                    setting.key());
        }
        assertEquals(15, document.getAsJsonArray("default_protected_enchantments").size());
        assertEquals(EnumSmartTradesSetting.values().length + 1, document.size());
    }

    @Test
    void savedChangesLoadAgainUnderTheJsonKeys() throws IOException {
        SmartTradesConfigManager.initialize(this.directory);
        EnumSmartTradesSetting.MAX_ENCHANTED_BOOK_TRADES.set(
                SmartTradesConfigManager.config(), false);
        assertTrue(SmartTradesConfigManager.save());
        assertFalse(this.written().get("max_enchanted_book_trades").getAsBoolean());
        assertTrue(this.written().get("max_enchanted_item_trades").getAsBoolean());

        SmartTradesConfigManager.initialize(this.directory);
        assertFalse(SmartTradesConfigManager.config().maxEnchantedBookTrades());
        assertTrue(SmartTradesConfigManager.config().maxEnchantedItemTrades());
    }

    @Test
    void aKeyMissingFromTheFileKeepsItsDefault() throws IOException {
        Files.writeString(this.file(), "{\"max_enchanted_item_trades\": false}");
        SmartTradesConfigManager.initialize(this.directory);
        assertTrue(SmartTradesConfigManager.config().maxEnchantedBookTrades());
        assertFalse(SmartTradesConfigManager.config().maxEnchantedItemTrades());
    }

    @Test
    void valuesThatAreNotBooleansAreRejectedAndKeptOnDisk() throws IOException {
        for (final String invalid :
                new String[] {
                    "{\"max_enchanted_book_trades\": \"false\"}",
                    "{\"max_enchanted_item_trades\": 0}",
                    "{\"max_enchanted_item_trades\": null}",
                    "[]"
                }) {
            Files.writeString(this.file(), invalid);
            SmartTradesConfigManager.initialize(this.directory);
            assertTrue(SmartTradesConfigManager.config().maxEnchantedBookTrades(), invalid);
            assertTrue(SmartTradesConfigManager.config().maxEnchantedItemTrades(), invalid);
            EnumSmartTradesSetting.MAX_ENCHANTED_ITEM_TRADES.set(
                    SmartTradesConfigManager.config(), false);
            assertFalse(SmartTradesConfigManager.save(), invalid);
            assertEquals(invalid, Files.readString(this.file()));
        }
    }

    @Test
    void theProtectedListAcceptsShortIdsAndRejectsAnythingElse() throws IOException {
        Files.writeString(
                this.file(),
                "{\"default_protected_enchantments\": [\"mending\", \"minecraft:mending\"]}");
        SmartTradesConfigManager.initialize(this.directory);
        assertEquals(
                List.of("minecraft:mending"),
                SmartTradesConfigManager.config().defaultProtectedEnchantments());
        for (final String invalid :
                List.of("null", "\"mending\"", "[null]", "[true]", "[5]", "[\"Not An Id\"]")) {
            Files.writeString(this.file(), "{\"default_protected_enchantments\": " + invalid + "}");
            assertFalse(SmartTradesConfigManager.reload(), invalid);
        }
        assertEquals(1, SmartTradesConfigManager.config().defaultProtectedEnchantments().size());
    }

    @Test
    void aFailedReloadKeepsTheValuesInEffectUntilAGoodFileIsRead() throws IOException {
        SmartTradesConfigManager.initialize(this.directory);
        EnumSmartTradesSetting.MAX_ENCHANTED_BOOK_TRADES.set(
                SmartTradesConfigManager.config(), false);
        assertTrue(SmartTradesConfigManager.save());

        Files.writeString(this.file(), "{broken");
        assertFalse(SmartTradesConfigManager.reload());
        assertFalse(SmartTradesConfigManager.config().maxEnchantedBookTrades());
        assertEquals("{broken", Files.readString(this.file()));

        Files.writeString(this.file(), "{\"max_enchanted_book_trades\": true}");
        assertTrue(SmartTradesConfigManager.reload());
        assertTrue(SmartTradesConfigManager.config().maxEnchantedBookTrades());
    }
}
