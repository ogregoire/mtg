package be.imgn.mtg.db;

import java.time.Instant;
import java.util.List;

/** What a sync did. */
public sealed interface SyncResult {
    /**
     * The database already contains the latest data that may be downloaded.
     *
     * @param since when Scryfall was last asked for new data
     * @param next when it can be asked again
     */
    record UpToDate(Instant since, Instant next) implements SyncResult {}

    /**
     * Nothing was requested, because the last check failed very recently.
     *
     * @param next when it can be tried again
     */
    record WaitAfterFailure(Instant next) implements SyncResult {}

    /**
     * The database got its first cards, so there is nothing to compare them with.
     *
     * @param downloaded whether there was new data, rather than only the local files
     * @param created whether there was no database before, rather than an empty one
     * @param cards how many cards it contains now
     */
    record Filled(boolean downloaded, boolean created, int cards) implements SyncResult {}

    /**
     * The database was filled again.
     *
     * @param downloaded whether there was new data, rather than only the local files
     * @param added the names of the new cards
     * @param removed the names of the cards that Scryfall no longer has, which stay in the database
     * @param changed the cards whose data changed in a way that affects the game
     */
    record Updated(boolean downloaded, List<String> added, List<String> removed, List<Change> changed)
            implements SyncResult {
        public Updated {
            added = List.copyOf(added);
            removed = List.copyOf(removed);
            changed = List.copyOf(changed);
        }
    }

    /**
     * How the data of a card changed.
     *
     * @param card the name of the card
     * @param differences one text for each difference, with the old and the new value
     */
    record Change(String card, List<String> differences) {
        public Change {
            differences = List.copyOf(differences);
        }
    }
}
