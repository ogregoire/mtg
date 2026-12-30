package be.imgn.mtg.db;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.json.JsonException;
import be.imgn.json.JsonParser;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.db.SyncPolicy.Decision;
import be.imgn.mtg.db.json.BulkList;
import be.imgn.mtg.db.json.SyncState;
import be.imgn.mtg.db.json.SyncState.LocalFile;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Keeps the card database up to date with the bulk files of Scryfall. */
public final class CardSync {
    /** The scope of the project, which a ban changes. */
    private static final String MODERN = "modern";

    private static final URI BULK_LIST = URI.create("https://api.scryfall.com/bulk-data");
    private static final String CARDS = "default_cards";
    private static final String RULINGS = "rulings";
    private static final List<String> TYPES = List.of(CARDS, RULINGS);
    private static final String STATE = "scryfall.json";

    private final ScryfallWeb web;
    private final Clock clock;
    private final SyncPolicy policy;
    private final Path downloads;
    private final Path database;
    private final Path temporary;

    /**
     * Creates the sync.
     *
     * @param web how to reach Scryfall
     * @param clock what time it is
     * @param refreshAfter how long the data is normally reused
     * @param directories where the files are
     */
    public CardSync(ScryfallWeb web, Clock clock, Duration refreshAfter, Directories directories) {
        this.web = web;
        this.clock = clock;
        this.policy = new SyncPolicy(clock, refreshAfter);
        this.downloads = directories.downloads();
        this.database = directories.database();
        this.temporary = directories.temporary();
    }

    /**
     * Upgrades the tables of an older database, with all its cards.
     *
     * @return whether there was something to upgrade
     * @throws IOException if it cannot be upgraded; the database is then as before
     */
    public boolean upgrade() throws IOException {
        Files.createDirectories(database);
        try {
            return Schema.upgrade(database, temporary);
        } catch (SQLException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    /**
     * Updates the database if Scryfall may be asked for new data and has some, or if the database is missing or empty.
     * It is upgraded first.
     *
     * @param force whether to ignore the normal period between two checks, but never the minimum
     * @return what was done
     * @throws IOException if the data cannot be downloaded or stored; the database is then as before
     */
    public SyncResult sync(boolean force) throws IOException {
        Files.createDirectories(downloads);
        upgrade();
        var state = SyncState.read(downloads.resolve(STATE));
        try {
            return switch (policy.decide(state, releases(), force)) {
                case Decision.WaitAfterFailure(var next) -> new SyncResult.WaitAfterFailure(next);
                case Decision.Reuse(var since, var next) when isCurrent(state) -> new SyncResult.UpToDate(since, next);
                case Decision.Reuse _ when isDownloaded(state) -> update(state, false);
                case Decision.Reuse _, Decision.Check _ -> check(state);
            };
        } catch (SQLException e) {
            throw new IOException(e);
        }
    }

    private SyncResult check(SyncState old) throws IOException, SQLException {
        var now = clock.instant();
        SyncState state;
        try {
            state = download(old, now);
        } catch (IOException | JsonException e) {
            old.failedAt(now).write(downloads.resolve(STATE));
            throw e;
        }
        state.write(downloads.resolve(STATE));
        if (isCurrent(state)) {
            return new SyncResult.UpToDate(now, now.plus(policy.refreshAfter()));
        }
        return update(state, true);
    }

    /** Downloads the files that changed. */
    private SyncState download(SyncState old, Instant now) throws IOException {
        var list = new JsonParser().parseAs(BulkList.class, web.get(BULK_LIST));
        var files = new ArrayList<LocalFile>();
        for (var type : TYPES) {
            var file = list.file(type);
            var target = downloads.resolve(file.fileName());
            var known = old.file(type).filter(local -> local.updatedAt().equals(file.updatedAt()));
            if (known.isEmpty() || !Files.exists(target)) {
                var partial = downloads.resolve(file.fileName() + ".part");
                try {
                    web.download(file.address(), partial);
                    Files.move(partial, target, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(partial);
                }
            }
            files.add(new LocalFile(type, file.updatedAt(), file.fileName()));
        }
        return new SyncState(now, null, files);
    }

    /** Builds a new database beside the old one, then replaces it. */
    private SyncResult update(SyncState state, boolean downloaded) throws IOException, SQLException {
        var target = database.resolve(CardDatabase.FILE);
        var building = database.resolve("new");
        var file = building.resolve(CardDatabase.FILE);
        Files.createDirectories(building);
        Files.deleteIfExists(file);
        SyncResult result;
        try {
            var previous = hasCards() ? Optional.of(target) : Optional.<Path>empty();
            new DatabaseWriter(temporary).write(file, local(state, CARDS), local(state, RULINGS), previous);
            result = compare(building, downloaded);
            Files.move(file, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(building);
        }
        deleteOldDownloads(state);
        return result;
    }

    private SyncResult compare(Path building, boolean downloaded) throws IOException, SQLException {
        if (!hasCards()) {
            var created = !Files.exists(database.resolve(CardDatabase.FILE));
            try (var first = CardDatabase.open(building, temporary)) {
                return new SyncResult.Filled(downloaded, created, first.size());
            }
        }
        var added = new ArrayList<String>();
        var changed = new ArrayList<SyncResult.Change>();
        var old = new LinkedHashMap<UUID, CardData>();
        var oldLegalities = new HashMap<String, Legality>();
        try (var before = CardDatabase.open(database, temporary)) {
            before.all().forEach(card -> old.put(card.oracleId(), card));
            oldLegalities.putAll(before.legalitiesIn(MODERN));
        }
        try (var after = CardDatabase.open(building, temporary)) {
            var legalities = after.legalitiesIn(MODERN);
            for (var card : after.all()) {
                var previous = old.remove(card.oracleId());
                if (previous == null) {
                    added.add(card.name());
                } else {
                    var differences = new ArrayList<>(card.changesSince(previous));
                    var id = card.oracleId().toString();
                    var oldLegality = oldLegalities.get(id);
                    var legality = legalities.getOrDefault(id, Legality.NOT_LEGAL);
                    if (oldLegality != null && legality != oldLegality) {
                        differences.add("legality in Modern: %s -> %s".formatted(oldLegality.code(), legality.code()));
                    }
                    if (!differences.isEmpty()) {
                        changed.add(new SyncResult.Change(card.name(), differences));
                    }
                }
            }
        }
        var removed = old.values().stream().map(CardData::name).toList();
        return new SyncResult.Updated(downloaded, added, removed, changed);
    }

    private void deleteOldDownloads(SyncState state) throws IOException {
        var current = names(state);
        var old = new ArrayList<Path>();
        try (var files = Files.newDirectoryStream(downloads, "{default-cards,rulings}-*.jsonl.gz")) {
            files.forEach(file -> {
                if (!current.contains(String.valueOf(file.getFileName()))) {
                    old.add(file);
                }
            });
        }
        for (var file : old) {
            Files.delete(file);
        }
    }

    private Path local(SyncState state, String type) throws IOException {
        return downloads.resolve(state.file(type)
                .orElseThrow(() -> new IOException("There is no local file of the type " + type))
                .name());
    }

    private boolean isDownloaded(SyncState state) {
        return state.files().size() == TYPES.size()
                && names(state).stream().allMatch(name -> Files.exists(downloads.resolve(name)));
    }

    /** Returns whether there is a database that is not empty. */
    private boolean hasCards() throws IOException, SQLException {
        var file = database.resolve(CardDatabase.FILE);
        if (!Files.exists(file) || Files.size(file) == 0) {
            return false;
        }
        try (var current = CardDatabase.open(database, temporary)) {
            return current.size() > 0;
        }
    }

    /** Returns whether the database was made from the downloaded files. */
    private boolean isCurrent(SyncState state) throws IOException, SQLException {
        if (!hasCards()) {
            return false;
        }
        try (var current = CardDatabase.open(database, temporary)) {
            return current.sources().equals(names(state));
        }
    }

    private List<LocalDate> releases() throws IOException, SQLException {
        if (!hasCards()) {
            return List.of();
        }
        try (var current = CardDatabase.open(database, temporary)) {
            return current.sets().stream().map(CardSet::releasedAt).toList();
        }
    }

    private static Set<String> names(SyncState state) {
        return state.files().stream().map(LocalFile::name).collect(Sets.toSet());
    }

    /**
     * Where the files are.
     *
     * @param downloads the directory of the bulk files
     * @param database the directory of the database
     * @param temporary the directory of other temporary files
     */
    public record Directories(Path downloads, Path database, Path temporary) {}
}
