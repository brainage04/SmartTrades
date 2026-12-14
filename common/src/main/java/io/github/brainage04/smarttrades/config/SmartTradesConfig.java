package io.github.brainage04.smarttrades.config;

import com.google.gson.annotations.SerializedName;

public final class SmartTradesConfig {
    public static final String MAX_ENCHANTED_BOOK_TRADES_KEY = "max_enchanted_book_trades";
    public static final String MAX_ENCHANTED_ITEM_TRADES_KEY = "max_enchanted_item_trades";

    @SerializedName(MAX_ENCHANTED_BOOK_TRADES_KEY)
    private volatile boolean maxEnchantedBookTrades = true;

    @SerializedName(MAX_ENCHANTED_ITEM_TRADES_KEY)
    private volatile boolean maxEnchantedItemTrades = true;

    public boolean maxEnchantedBookTrades() {
        return this.maxEnchantedBookTrades;
    }

    public void setMaxEnchantedBookTrades(final boolean value) {
        this.maxEnchantedBookTrades = value;
    }

    public boolean maxEnchantedItemTrades() {
        return this.maxEnchantedItemTrades;
    }

    public void setMaxEnchantedItemTrades(final boolean value) {
        this.maxEnchantedItemTrades = value;
    }
}
