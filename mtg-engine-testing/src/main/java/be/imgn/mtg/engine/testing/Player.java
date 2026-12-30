package be.imgn.mtg.engine.testing;

import be.imgn.mtg.engine.state.PlayerId;
import java.util.Arrays;
import java.util.Locale;

/** A player, in turn order. */
public enum Player {
    /** The first player. */
    ALICE(0),
    /** The second player. */
    BOB(1),
    /** The third player. */
    CAROL(2),
    /** The fourth player. */
    DAVE(3);

    private final int seat;

    Player(int seat) {
        this.seat = seat;
    }

    PlayerId id() {
        return new PlayerId(seat);
    }

    static Player of(PlayerId id) {
        return Arrays.stream(values())
                .filter(player -> player.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    /** Returns the name by which a test can refer to this player. */
    @Override
    public String toString() {
        return name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
    }
}
