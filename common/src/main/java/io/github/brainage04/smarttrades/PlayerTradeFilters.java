package io.github.brainage04.smarttrades;

import io.github.brainage04.brainagelib.storage.JsonFile;
import io.github.brainage04.brainagelib.storage.WorldPlayerStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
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

    synchronized Change remove(final UUID player, final TradeFilter filter) {
        final PlayerFilters filters = this.store.get(player);
        if (!filters.filters.remove(StoredFilter.of(filter))) {
            return Change.UNCHANGED;
        }
        return new Change(true, this.save());
    }

    public Change clear(final ServerPlayer player) {
        return this.clear(player.getUUID());
    }

    synchronized Change clear(final UUID player) {
        final PlayerFilters filters = this.store.get(player);
        if (filters.filters.isEmpty()) {
            return Change.UNCHANGED;
        }
        filters.filters.clear();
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
        return Optional.empty();
    }

    /** One player's stored entry; Gson fills it in, so every field can arrive as null. */
    static final class PlayerFilters {
        private List<StoredFilter> filters = new ArrayList<>();

        List<StoredFilter> filters() {
            return this.filters;
        }

        void normalize() {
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
