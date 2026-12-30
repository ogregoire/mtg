package be.imgn.mtg.engine.game;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.oracle.ability.Ability;

/** What a player with priority can do. */
@Rule("117.1")
public sealed interface PlayerAction {
    /** Do nothing. */
    @Rule("117.3d")
    record Pass() implements PlayerAction {}

    /**
     * Play a land.
     *
     * @param card the land
     */
    @Rule("116.2a")
    record PlayLand(ObjectId card) implements PlayerAction {
        public PlayLand {
            requireNonNull(card, "card");
        }
    }

    /**
     * Cast a spell.
     *
     * @param card the card
     */
    @Rule("601.2")
    record Cast(ObjectId card) implements PlayerAction {
        public Cast {
            requireNonNull(card, "card");
        }
    }

    /**
     * Activate an ability.
     *
     * @param object the object that has the ability
     * @param ability the ability
     */
    @Rule("602.2")
    record Activate(ObjectId object, Ability.Activated ability) implements PlayerAction {
        public Activate {
            requireNonNull(object, "object");
            requireNonNull(ability, "ability");
        }
    }

    /** Leave the game. */
    @Rule("104.3a")
    record Concede() implements PlayerAction {}
}
