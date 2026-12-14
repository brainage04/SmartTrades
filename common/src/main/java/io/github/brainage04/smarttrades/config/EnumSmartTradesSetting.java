package io.github.brainage04.smarttrades.config;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

public enum EnumSmartTradesSetting {
    MAX_ENCHANTED_BOOK_TRADES(
            SmartTradesConfig.MAX_ENCHANTED_BOOK_TRADES_KEY,
            SmartTradesConfig::maxEnchantedBookTrades,
            SmartTradesConfig::setMaxEnchantedBookTrades),
    MAX_ENCHANTED_ITEM_TRADES(
            SmartTradesConfig.MAX_ENCHANTED_ITEM_TRADES_KEY,
            SmartTradesConfig::maxEnchantedItemTrades,
            SmartTradesConfig::setMaxEnchantedItemTrades);

    private final String key;
    private final Predicate<SmartTradesConfig> getter;
    private final BiConsumer<SmartTradesConfig, Boolean> setter;

    EnumSmartTradesSetting(
            final String key,
            final Predicate<SmartTradesConfig> getter,
            final BiConsumer<SmartTradesConfig, Boolean> setter) {
        this.key = key;
        this.getter = getter;
        this.setter = setter;
    }

    public String key() {
        return this.key;
    }

    public boolean get(final SmartTradesConfig config) {
        return this.getter.test(config);
    }

    public void set(final SmartTradesConfig config, final boolean value) {
        this.setter.accept(config, value);
    }
}
