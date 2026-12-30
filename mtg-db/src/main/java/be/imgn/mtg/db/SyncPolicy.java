package be.imgn.mtg.db;

import be.imgn.mtg.db.json.SyncState;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;

/**
 * Decides when Scryfall may be asked for new card data, following its guidance on how often to download.
 *
 * @param clock what time it is
 * @param refreshAfter how long the data is normally reused
 */
record SyncPolicy(Clock clock, Duration refreshAfter) {
    /** The minimum that Scryfall asks for. */
    private static final Duration SHORTEST_REFRESH = Duration.ofHours(24);

    private static final Duration AFTER_FAILURE = Duration.ofMinutes(10);

    /**
     * Decides what to do now.
     *
     * @param state the last checks
     * @param releases when the sets in the local data were or will be released
     * @param force whether to ignore the normal period, but not the minimum
     */
    Decision decide(SyncState state, Collection<LocalDate> releases, boolean force) {
        var now = clock.instant();
        var failure = state.lastFailure();
        if (failure != null && now.isBefore(failure.plus(AFTER_FAILURE))) {
            return new Decision.WaitAfterFailure(failure.plus(AFTER_FAILURE));
        }
        var success = state.lastSuccess();
        if (success == null) {
            return new Decision.Check();
        }
        var shortened = force || releasedSince(success, now, releases);
        var next = success.plus(shortened ? SHORTEST_REFRESH : refreshAfter);
        return now.isBefore(next) ? new Decision.Reuse(success, next) : new Decision.Check();
    }

    private boolean releasedSince(Instant check, Instant now, Collection<LocalDate> releases) {
        var checkDate = LocalDate.ofInstant(check, clock.getZone());
        var today = LocalDate.ofInstant(now, clock.getZone());
        return releases.stream().anyMatch(release -> release.isAfter(checkDate) && !release.isAfter(today));
    }

    /** What to do now. */
    sealed interface Decision {
        /** Ask Scryfall whether there is new data. */
        record Check() implements Decision {}

        /**
         * Reuse the local data without any request.
         *
         * @param since when it was last checked
         * @param next when it can be refreshed
         */
        record Reuse(Instant since, Instant next) implements Decision {}

        /**
         * Do nothing, because the last check failed very recently.
         *
         * @param next when it can be tried again
         */
        record WaitAfterFailure(Instant next) implements Decision {}
    }
}
