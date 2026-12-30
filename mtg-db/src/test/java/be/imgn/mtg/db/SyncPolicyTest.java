package be.imgn.mtg.db;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.db.SyncPolicy.Decision;
import be.imgn.mtg.db.json.SyncState;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class SyncPolicyTest {
    private static final Instant NOW = Instant.parse("2026-06-10T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-06-10");

    private final SyncPolicy policy = new SyncPolicy(Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofDays(7));

    private static SyncState checked(Duration ago) {
        return new SyncState(NOW.minus(ago), null, List.of());
    }

    @Test
    void checksWhenThereIsNoData() {
        assertThat(policy.decide(new SyncState(null, null, List.of()), List.of(), false))
                .isInstanceOf(Decision.Check.class);
    }

    @Test
    void reusesTheDataForSevenDays() {
        assertThat(policy.decide(checked(Duration.ofDays(6)), List.of(), false))
                .isEqualTo(new Decision.Reuse(NOW.minus(Duration.ofDays(6)), NOW.plus(Duration.ofDays(1))));
        assertThat(policy.decide(checked(Duration.ofDays(7)), List.of(), false)).isInstanceOf(Decision.Check.class);
    }

    @Test
    void reusesTheDataForOneDayAfterARelease() {
        var releases = List.of(TODAY);

        assertThat(policy.decide(checked(Duration.ofDays(2)), releases, false)).isInstanceOf(Decision.Check.class);
        assertThat(policy.decide(checked(Duration.ofHours(20)), releases, false))
                .isInstanceOf(Decision.Reuse.class);
        assertThat(policy.decide(checked(Duration.ofDays(2)), List.of(TODAY.plusDays(1), TODAY.minusDays(2)), false))
                .isInstanceOf(Decision.Reuse.class);
    }

    @Test
    void forceSkipsTheSevenDaysButNotTheMinimum() {
        assertThat(policy.decide(checked(Duration.ofHours(25)), List.of(), true))
                .isInstanceOf(Decision.Check.class);
        assertThat(policy.decide(checked(Duration.ofHours(23)), List.of(), true))
                .isEqualTo(new Decision.Reuse(NOW.minus(Duration.ofHours(23)), NOW.plus(Duration.ofHours(1))));
    }

    @Test
    void waitsTenMinutesAfterAFailure() {
        var failed = checked(Duration.ofDays(8)).failedAt(NOW.minus(Duration.ofMinutes(9)));

        assertThat(policy.decide(failed, List.of(), true))
                .isEqualTo(new Decision.WaitAfterFailure(NOW.plus(Duration.ofMinutes(1))));
        assertThat(policy.decide(
                        checked(Duration.ofDays(8)).failedAt(NOW.minus(Duration.ofMinutes(10))), List.of(), false))
                .isInstanceOf(Decision.Check.class);
    }
}
