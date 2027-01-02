package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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

    /** A spell or ability is countered. */
    @Rule("701.6a")
    record Counter(ObjectId spell) implements Action {
        @Override
        public Subject affected() {
            return spell;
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

    /**
     * A player loses life.
     *
     * @param player the player
     * @param amount how much
     * @param fromDamage whether it is the result of damage
     * @param earlier the life that the player loses at the same time because of other damage
     */
    @Rule({"119.3", "120.3a"})
    record LoseLife(PlayerId player, int amount, boolean fromDamage, int earlier) implements Action {
        LoseLife(PlayerId player, int amount) {
            this(player, amount, false, 0);
        }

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

    /**
     * An Aura, Equipment or Fortification on the battlefield is put onto an object or player, or becomes unattached.
     *
     * @param permanent what is attached
     * @param to what it is attached to from now on, if anything
     */
    @Rule({"701.3a", "701.3c", "701.3d"})
    record Attach(ObjectId permanent, Optional<Subject> to) implements Action {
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

    /** Counters are removed from an object, as many as it has at most. */
    @Rule("122.1")
    record RemoveCounters(ObjectId object, CounterKind kind, int count) implements Action {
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

    /**
     * A player flips one coin.
     *
     * @param player the player
     * @param called whether the player calls a side, and so wins or loses the flip
     */
    @Rule({"705.1", "705.2"})
    record Flip(PlayerId player, boolean called) implements Action {
        @Override
        public Subject affected() {
            return player;
        }
    }

    /**
     * Effects happen instead of an event.
     *
     * @param player the player of the event
     * @param effects the effects
     * @param frame what their words refer to
     * @param applied the replacement effects that can't apply again to what the effects do
     */
    @Rule({"614.5", "614.6"})
    record Instead(PlayerId player, List<Effect> effects, Frame frame, Set<Object> applied) implements Action {
        @Override
        public Subject affected() {
            return player;
        }
    }
}
