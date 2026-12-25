package io.github.brainage04.smarttrades.config;

import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public enum EnumSmartTradesSetting {
    MAX_ENCHANTED_BOOK_TRADES(
            SmartTradesConfig.MAX_ENCHANTED_BOOK_TRADES_KEY,
            "Max Enchanted Book Trades",
            SmartTradesConfig::maxEnchantedBookTrades,
            SmartTradesConfig::setMaxEnchantedBookTrades),
    MAX_ENCHANTED_ITEM_TRADES(
            SmartTradesConfig.MAX_ENCHANTED_ITEM_TRADES_KEY,
            "Max Enchanted Item Trades",
            SmartTradesConfig::maxEnchantedItemTrades,
            SmartTradesConfig::setMaxEnchantedItemTrades),
    RAISE_ENCHANTED_ITEM_PRICES(
            SmartTradesConfig.RAISE_ENCHANTED_ITEM_PRICES_KEY,
            "Raise Enchanted Item Prices",
            SmartTradesConfig::raiseEnchantedItemPrices,
            SmartTradesConfig::setRaiseEnchantedItemPrices);

    private final String key;
    private final Component displayName;
    private final Predicate<SmartTradesConfig> getter;
    private final BiConsumer<SmartTradesConfig, Boolean> setter;

    EnumSmartTradesSetting(
            final String key,
            final String english,
            final Predicate<SmartTradesConfig> getter,
            final BiConsumer<SmartTradesConfig, Boolean> setter) {
        this.key = key;
        this.displayName = Component.translatableWithFallback("config.smarttrades." + key, english);
        this.getter = getter;
        this.setter = setter;
    }

    public String key() {
        return this.key;
    }

    /** The name in chat. Players without the mod see the English one. */
    public MutableComponent displayName() {
        return this.displayName.copy();
    }

    public boolean get(final SmartTradesConfig config) {
        return this.getter.test(config);
    }

    public void set(final SmartTradesConfig config, final boolean value) {
        this.setter.accept(config, value);
    }
}
