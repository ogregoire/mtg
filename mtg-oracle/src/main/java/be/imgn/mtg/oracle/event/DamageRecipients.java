package be.imgn.mtg.oracle.event;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import java.util.List;

/** What damage is dealt to: {@link Objects}, players, some of both, a subject such as "any target", or anything. */
@Rule({"120.1", "120.1a"})
public sealed interface DamageRecipients
        permits Objects,
                Selection.Subject,
                DamageRecipients.Players,
                DamageRecipients.Either,
                DamageRecipients.Anything {
    /**
     * Players.
     *
     * @param players which players
     */
    record Players(Selection.OfPlayers players) implements DamageRecipients {
        public Players {
            requireNonNull(players, "players");
        }
    }

    /**
     * One of several recipients, as in "a permanent or player".
     *
     * @param recipients the recipients
     */
    record Either(List<DamageRecipients> recipients) implements DamageRecipients {
        public Either {
            recipients = List.copyOf(recipients);
        }
    }

    /** Recipients that the text does not name. */
    @Rule("603.2c")
    enum Anything implements DamageRecipients {
        /** All that a source deals damage to at once, which is one event. */
        ANYTHING
    }
}
