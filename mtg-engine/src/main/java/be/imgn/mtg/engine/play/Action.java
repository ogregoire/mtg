package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.select.Zone;

/** Something that is about to happen, and that replacement effects can still change. */
@Rule("614.1")
sealed interface Action {
    /** Returns the object or player that the action affects. */
    @Rule("616.1")
    Subject affected();

    /** Returns how much of something there is. Nothing happens if that is zero. */
    @Rule({"119.10", "120.8"})
    default int size() {
        return 1;
    }

    /** An object moves to another zone. */
    @Rule("400.7")
    record Move(ObjectId object, Zone to, Entry entry) implements Action {
        @Override
        public Subject affected() {
            return object;
        }
    }

    /** A token is created. Its owner is its controller. */
    @Rule({"111.2", "701.7a"})
    record Create(TokenDefinition token, Entry entry) implements Action {
        @Override
        public Subject affected() {
            return entry.controller();
        }
    }

    /** A permanent is destroyed. */
    @Rule({"701.8a", "701.19c"})
    record Destroy(ObjectId permanent, boolean canBeRegenerated) implements Action {
        /** Destroys a permanent that can be regenerated. */
        Destroy(ObjectId permanent) {
            this(permanent, true);
        }

        @Override
        public Subject affected() {
            return permanent;
        }
    }

    /** Damage is dealt. */
    @Rule("120.1")
    record Damage(ObjectView source, Subject recipient, int amount, boolean combat) implements Action {
        @Override
        public Subject affected() {
            return recipient;
        }

        @Override
        public int size() {
            return amount;
        }
    }

    /** A player gains life. */
    @Rule("119.3")
    record GainLife(PlayerId player, int amount) implements Action {
        @Override
        public Subject affected() {
            return player;
        }

        @Override
        public int size() {
            return amount;
        }
    }

    /** A player loses life. */
    @Rule("119.3")
    record LoseLife(PlayerId player, int amount) implements Action {
        @Override
        public Subject affected() {
            return player;
        }

        @Override
        public int size() {
            return amount;
        }
    }

    /** A player draws one card. */
    @Rule("121.1")
    record Draw(PlayerId player) implements Action {
        @Override
        public Subject affected() {
            return player;
        }
    }

    /** A permanent becomes tapped. */
    @Rule("701.26a")
    record Tap(ObjectId permanent) implements Action {
        @Override
        public Subject affected() {
            return permanent;
        }
    }

    /** A permanent becomes untapped. */
    @Rule("701.26b")
    record Untap(ObjectId permanent) implements Action {
        @Override
        public Subject affected() {
            return permanent;
        }
    }

    /** Counters are put on an object. */
    @Rule("122.1")
    record PutCounters(ObjectId object, CounterKind kind, int count) implements Action {
        @Override
        public Subject affected() {
            return object;
        }

        @Override
        public int size() {
            return count;
        }
    }

    /** What happens to a permanent instead of being destroyed. */
    @Rule("701.19a")
    record Regenerate(ObjectId permanent) implements Action {
        @Override
        public Subject affected() {
            return permanent;
        }
    }

    /** A card is discarded, which then moves it. */
    @Rule("701.9a")
    record Discard(ObjectId card) implements Action {
        @Override
        public Subject affected() {
            return card;
        }
    }
}
