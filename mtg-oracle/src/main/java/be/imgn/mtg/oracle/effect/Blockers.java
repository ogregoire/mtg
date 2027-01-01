package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.value.Amount;

/** By what a creature can't be blocked: the words after "can't be blocked". */
@Rule("509.1b")
public sealed interface Blockers {
    /** What "except by" can be said of. */
    sealed interface Excepted extends Blockers permits Matching, AtLeast {}

    /** By anything: the card says only "can't be blocked". */
    record Anything() implements Blockers {}

    /**
     * By certain creatures, as in "by Walls".
     *
     * @param filter which creatures
     */
    record Matching(ObjectFilter filter) implements Excepted {
        public Matching {
            requireNonNull(filter, "filter");
        }
    }

    /**
     * By a number of creatures or more, as in "three or more creatures".
     *
     * @param amount how many creatures
     */
    record AtLeast(Amount amount) implements Excepted {
        public AtLeast {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * By more than a number of creatures, as in "more than one creature".
     *
     * @param amount how many creatures
     */
    record MoreThan(Amount amount) implements Blockers {
        public MoreThan {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * By everything else than these blockers, as in "except by Walls" and "except by three or more creatures".
     *
     * @param blockers the only blockers that can block
     */
    @Rule("702.111b")
    record Except(Excepted blockers) implements Blockers {
        public Except {
            requireNonNull(blockers, "blockers");
        }
    }
}
