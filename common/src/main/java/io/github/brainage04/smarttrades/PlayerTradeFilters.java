package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.storage.JsonFile;
import io.github.brainage04.brainagelib.storage.WorldPlayerStore;
import io.github.brainage04.smarttrades.config.SmartTradesConfigManager;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * Every player's trade filters, stored in {@code smarttrades-players.json} in the config directory.
 * A file that fails to load is kept unchanged; filter changes then apply for the session only.
 */
public final class PlayerTradeFilters {
    public static final String FILE_NAME = "smarttrades-players.json";

    private static final PlayerTradeFilters SHARED = new PlayerTradeFilters();

    private WorldPlayerStore<PlayerFilters> store = newStore();
    private Path file;
    private boolean reloadFailed;

    public PlayerTradeFilters() {}

    public static PlayerTradeFilters shared() {
        return SHARED;
    }

    /**
     * The result of changing a player's filters: whether anything changed, and whether it was
     * saved.
     */
    public record Change(boolean changed, boolean saved) {
        private static final Change UNCHANGED = new Change(false, true);
    }

    private static WorldPlayerStore<PlayerFilters> newStore() {
        return WorldPlayerStore.builder(FILE_NAME, PlayerFilters.class, PlayerFilters::new)
                .normalizer(PlayerFilters::normalize)
                .description("SmartTrades player filters")
                .logger(SmartTrades.LOGGER)
                .build();
    }

    public synchronized JsonFile.ILoadResult<?> load(final Path file) {
        this.file = file;
        this.reloadFailed = false;
        return this.store.load(file);
    }

    public enum EnumReload {
        RELOADED,
        RECREATED,
        FAILED
    }

    /**
     * Reads the file again and replaces the filters in memory when it loads. A missing file reloads
     * as no filters and is recreated. A file that fails to load keeps the current filters and stops
     * saving until a later reload succeeds, so the file is not overwritten.
     */
    public synchronized EnumReload reload() {
        if (this.file == null) {
            return EnumReload.FAILED;
        }
        final WorldPlayerStore<PlayerFilters> candidate = newStore();
        final JsonFile.ILoadResult<?> result = candidate.load(this.file);
        final boolean missing = result instanceof JsonFile.ILoadResult.Missing<?>;
        if (missing ? candidate.save().saved() : result instanceof JsonFile.ILoadResult.Loaded<?>) {
            this.store = candidate;
            this.reloadFailed = false;
            return missing ? EnumReload.RECREATED : EnumReload.RELOADED;
        }
        this.reloadFailed = true;
        return EnumReload.FAILED;
    }

    private boolean save() {
        return !this.reloadFailed && this.store.save().saved();
    }

    synchronized Path file() {
        return this.file;
    }

    public synchronized void close() {
        if (!this.reloadFailed) {
            this.store.close();
        }
    }

    public List<TradeFilter> get(final ServerPlayer player) {
        return this.get(player.getUUID());
    }

    synchronized List<TradeFilter> get(final UUID player) {
        return this.store.get(player).filters().stream()
                .map(StoredFilter::toFilter)
                .flatMap(Optional::stream)
                .toList();
    }

    public Change add(final ServerPlayer player, final TradeFilter filter) {
        return this.add(player.getUUID(), filter);
    }

    synchronized Change add(final UUID player, final TradeFilter filter) {
        final StoredFilter stored = StoredFilter.of(filter);
        final PlayerFilters filters = this.store.getOrCreate(player);
        if (filters.filters.contains(stored)) {
            return Change.UNCHANGED;
        }
        filters.filters.add(stored);
        return new Change(true, this.save());
    }

    public Change remove(final ServerPlayer player, final TradeFilter filter) {
        return this.remove(player.getUUID(), filter);
    }

    /** Removes the player's own filter and, for an enchanted book, the server's default too. */
    synchronized Change remove(final UUID player, final TradeFilter filter) {
        final PlayerFilters filters = this.store.getOrCreate(player);
        final boolean removed = filters.filters.remove(StoredFilter.of(filter));
        final String defaultId =
                filter.item().equals(TradeFilter.ENCHANTED_BOOK)
                        ? filter.enchantment().map(Identifier::toString).orElse(null)
                        : null;
        final boolean dropped =
                defaultId != null
                        && activeDefaults(filters).contains(defaultId)
                        && filters.removedDefaults.add(defaultId);
        return removed || dropped ? new Change(true, this.save()) : Change.UNCHANGED;
    }

    /** The server's default enchantments that exist and that the player has not removed. */
    public synchronized List<Identifier> defaults(final ServerPlayer player) {
        final var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        return activeDefaults(this.store.get(player.getUUID())).stream()
                .map(Identifier::parse)
                .filter(enchantments::containsKey)
                .toList();
    }

    private static List<String> activeDefaults(final PlayerFilters filters) {
        return SmartTradesConfigManager.config().defaultProtectedEnchantments().stream()
                .filter(id -> !filters.removedDefaults.contains(id))
                .toList();
    }

    synchronized boolean firstHint(final UUID player) {
        final PlayerFilters filters = this.store.getOrCreate(player);
        if (filters.hinted) {
            return false;
        }
        filters.hinted = true;
        this.save();
        return true;
    }

    synchronized boolean introduce(final UUID player) {
        final PlayerFilters filters = this.store.getOrCreate(player);
        if (filters.introduced) {
            return false;
        }
        filters.introduced = true;
        this.save();
        return true;
    }

    public Change clear(final ServerPlayer player) {
        return this.clear(player.getUUID(), this.defaults(player));
    }

    synchronized Change clear(final UUID player, final List<Identifier> defaults) {
        final PlayerFilters filters = this.store.getOrCreate(player);
        if (filters.filters.isEmpty() && defaults.isEmpty()) {
            return Change.UNCHANGED;
        }
        filters.filters.clear();
        defaults.forEach(id -> filters.removedDefaults.add(id.toString()));
        return new Change(true, this.save());
    }

    public Optional<TradeFilter> protectedBy(
            final ServerPlayer player, final MerchantOffers offers) {
        return this.protectedBy(player.getUUID(), offers);
    }

    Optional<TradeFilter> protectedBy(final UUID player, final MerchantOffers offers) {
        for (final TradeFilter filter : this.get(player)) {
            if (offers.stream().anyMatch(offer -> filter.matches(offer.getResult()))) {
                return Optional.of(filter);
            }
        }
        return this.defaultProtectedBy(player, offers);
    }

    /**
     * Defaults hold only enchanted books, and only from the enchantment's highest level up, so that
     * a Sharpness I book does not stop a reroll.
     */
    private synchronized Optional<TradeFilter> defaultProtectedBy(
            final UUID player, final MerchantOffers offers) {
        final List<String> defaults = activeDefaults(this.store.get(player));
        for (final MerchantOffer offer : offers) {
            if (!offer.getResult().is(Items.ENCHANTED_BOOK)) {
                continue;
            }
            final ItemEnchantments stored =
                    offer.getResult()
                            .getOrDefault(
                                    DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            for (final var entry : stored.entrySet()) {
                final Identifier id =
                        entry.getKey().unwrapKey().map(ResourceKey::identifier).orElse(null);
                if (id != null
                        && entry.getIntValue() >= entry.getKey().value().getMaxLevel()
                        && defaults.contains(id.toString())) {
                    return Optional.of(
                            new TradeFilter(TradeFilter.ENCHANTED_BOOK, Optional.of(id)));
                }
            }
        }
        return Optional.empty();
    }

    /** One player's stored entry; Gson fills it in, so every field can arrive as null. */
    static final class PlayerFilters {
        private List<StoredFilter> filters = new ArrayList<>();
        private Set<String> removedDefaults = new LinkedHashSet<>();
        private boolean hinted;
        private boolean introduced;

        List<StoredFilter> filters() {
            return this.filters;
        }

        void normalize() {
            final Set<String> removed = new LinkedHashSet<>();
            if (this.removedDefaults != null) {
                for (final String entry : this.removedDefaults) {
                    final Identifier id = entry == null ? null : Identifier.tryParse(entry);
                    if (id != null) {
                        removed.add(id.toString());
                    }
                }
            }
            this.removedDefaults = removed;
            if (this.filters == null) {
                this.filters = new ArrayList<>();
                return;
            }
            final LinkedHashSet<StoredFilter> valid = new LinkedHashSet<>();
            for (final StoredFilter filter : this.filters) {
                if (filter != null) {
                    // A hand-edited id may leave out its namespace, which would hide it from
                    // remove.
                    filter.toFilter().map(StoredFilter::of).ifPresent(valid::add);
                }
            }
            this.filters = new ArrayList<>(valid);
        }
    }

    record StoredFilter(String item, String enchantment) {
        static StoredFilter of(final TradeFilter filter) {
            return new StoredFilter(
                    filter.item().toString(),
                    filter.enchantment().map(Identifier::toString).orElse(null));
        }

        Optional<TradeFilter> toFilter() {
            final Identifier itemId = this.item == null ? null : Identifier.tryParse(this.item);
            if (itemId == null) {
                return Optional.empty();
            }
            if (this.enchantment == null) {
                return Optional.of(new TradeFilter(itemId, Optional.empty()));
            }
            final Identifier enchantmentId = Identifier.tryParse(this.enchantment);
            return enchantmentId == null
                    ? Optional.empty()
                    : Optional.of(new TradeFilter(itemId, Optional.of(enchantmentId)));
        }
    }
}
