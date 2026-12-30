package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;

/** An ability of an object. */
@Rule("113.3")
public sealed interface Ability
        permits Ability.Spell, Ability.Activated, Ability.Triggered, Ability.Static, KeywordAbility {
    /**
     * What an instant or sorcery does as it resolves.
     *
     * @param instructions the instructions
     */
    @Rule("113.3a")
    record Spell(Instructions instructions) implements Ability {
        public Spell {
            requireNonNull(instructions, "instructions");
        }
    }

    /**
     * An ability that a player can activate by paying a cost.
     *
     * @param cost the cost
     * @param instructions what it does
     * @param limits when it can be activated
     */
    @Rule("113.3b")
    record Activated(Cost cost, Instructions instructions, List<ActivationLimit> limits) implements Ability {
        public Activated {
            requireNonNull(cost, "cost");
            requireNonNull(instructions, "instructions");
            limits = List.copyOf(limits);
        }
    }

    /**
     * An ability that triggers when something happens.
     *
     * @param event what it waits for
     * @param condition the intervening "if" clause
     * @param instructions what it does
     */
    @Rule("113.3c")
    record Triggered(EventPattern event, Condition condition, Instructions instructions) implements Ability {
        public Triggered {
            requireNonNull(event, "event");
            requireNonNull(condition, "condition");
            requireNonNull(instructions, "instructions");
        }
    }

    /**
     * A statement that is simply true.
     *
     * @param condition when it is true
     * @param effects the continuous effects
     */
    @Rule("113.3d")
    record Static(Condition condition, List<Continuous> effects) implements Ability {
        public Static {
            requireNonNull(condition, "condition");
            effects = List.copyOf(effects);
        }

        /**
         * Creates an ability with one effect.
         *
         * @param condition when it applies
         * @param effect what it does
         */
        public Static(Condition condition, Continuous effect) {
            this(condition, List.of(effect));
        }
    }
}
