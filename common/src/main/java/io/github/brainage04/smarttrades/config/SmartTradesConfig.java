package io.github.brainage04.smarttrades.config;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.resources.Identifier;

public final class SmartTradesConfig {
    public static final String MAX_ENCHANTED_BOOK_TRADES_KEY = "max_enchanted_book_trades";
    public static final String MAX_ENCHANTED_ITEM_TRADES_KEY = "max_enchanted_item_trades";
    public static final String RAISE_ENCHANTED_ITEM_PRICES_KEY = "raise_enchanted_item_prices";
    public static final String DEFAULT_PROTECTED_ENCHANTMENTS_KEY =
            "default_protected_enchantments";

    private static final String WANTED_BY_NEARLY_EVERYONE =
            """
            mending unbreaking protection feather_falling
            sharpness smite looting power infinity
            efficiency fortune silk_touch respiration aqua_affinity depth_strider
            """;

    @SerializedName(MAX_ENCHANTED_BOOK_TRADES_KEY)
    private volatile boolean maxEnchantedBookTrades = true;

    @SerializedName(MAX_ENCHANTED_ITEM_TRADES_KEY)
    private volatile boolean maxEnchantedItemTrades = true;

    @SerializedName(RAISE_ENCHANTED_ITEM_PRICES_KEY)
    private volatile boolean raiseEnchantedItemPrices;

    @SerializedName(DEFAULT_PROTECTED_ENCHANTMENTS_KEY)
    private volatile List<String> defaultProtectedEnchantments =
            WANTED_BY_NEARLY_EVERYONE
                    .lines()
                    .flatMap(line -> Stream.of(line.split(" ")))
                    .map(path -> Identifier.withDefaultNamespace(path).toString())
                    .toList();

    public boolean maxEnchantedBookTrades() {
        return this.maxEnchantedBookTrades;
    }

    public void setMaxEnchantedBookTrades(final boolean value) {
        this.maxEnchantedBookTrades = value;
    }

    /** Full IDs, without duplicates. */
    public List<String> defaultProtectedEnchantments() {
        return this.defaultProtectedEnchantments;
    }

    public void setDefaultProtectedEnchantments(final List<String> ids) {
        this.defaultProtectedEnchantments = List.copyOf(ids);
    }

    public boolean maxEnchantedItemTrades() {
        return this.maxEnchantedItemTrades;
    }

    public void setMaxEnchantedItemTrades(final boolean value) {
        this.maxEnchantedItemTrades = value;
    }

    public boolean raiseEnchantedItemPrices() {
        return this.raiseEnchantedItemPrices;
    }

    public void setRaiseEnchantedItemPrices(final boolean value) {
        this.raiseEnchantedItemPrices = value;
    }
}
