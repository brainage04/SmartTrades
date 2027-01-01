package io.github.brainage04.smarttrades.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import io.github.brainage04.brainagelib.storage.ConfigFile;
import io.github.brainage04.smarttrades.SmartTrades;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.Identifier;

/**
 * The global {@code smarttrades.json}. A file that fails to load keeps the values in effect and is
 * not overwritten until a later reload succeeds; changes made meanwhile apply for the session only.
 */
public final class SmartTradesConfigManager {
    public static final String FILE_NAME = "smarttrades.json";

    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static ConfigFile<SmartTradesConfig> file;

    private SmartTradesConfigManager() {}

    public static synchronized void initialize(final Path configDirectory) {
        file =
                ConfigFile.builder(
                                configDirectory.resolve(FILE_NAME),
                                GSON,
                                SmartTradesConfig.class,
                                new SmartTradesConfig())
                        .decoder(SmartTradesConfigManager::decode)
                        .description("SmartTrades configuration")
                        .logger(SmartTrades.LOGGER)
                        .build();
        file.loadOrCreate();
    }

    public static synchronized SmartTradesConfig config() {
        return file.value();
    }

    public static synchronized boolean save() {
        return file.save();
    }

    public static synchronized boolean reload() {
        return file.reload();
    }

    private static SmartTradesConfig decode(final JsonElement element) {
        if (!(element instanceof JsonObject object)) {
            throw new JsonParseException("Expected a JSON object");
        }
        for (final EnumSmartTradesSetting setting : EnumSmartTradesSetting.values()) {
            final JsonElement value = object.get(setting.key());
            if (value != null
                    && !(value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean())) {
                throw new JsonParseException(setting.key() + " must be true or false");
            }
        }
        final JsonElement protectedIds =
                object.get(SmartTradesConfig.DEFAULT_PROTECTED_ENCHANTMENTS_KEY);
        final List<String> ids = protectedIds == null ? null : enchantmentIds(protectedIds);
        final SmartTradesConfig config = GSON.fromJson(object, SmartTradesConfig.class);
        if (ids != null) {
            config.setDefaultProtectedEnchantments(ids);
        }
        return config;
    }

    private static List<String> enchantmentIds(final JsonElement element) {
        if (!(element instanceof JsonArray array)) {
            throw new JsonParseException(
                    SmartTradesConfig.DEFAULT_PROTECTED_ENCHANTMENTS_KEY
                            + " must be a list of enchantment IDs");
        }
        final Set<String> ids = new LinkedHashSet<>();
        for (final JsonElement entry : array) {
            final Identifier id =
                    entry instanceof JsonPrimitive value && value.isString()
                            ? Identifier.tryParse(value.getAsString())
                            : null;
            if (id == null) {
                throw new JsonParseException(
                        SmartTradesConfig.DEFAULT_PROTECTED_ENCHANTMENTS_KEY
                                + " contains an invalid enchantment ID: "
                                + entry);
            }
            ids.add(id.toString());
        }
        return List.copyOf(ids);
    }
}
