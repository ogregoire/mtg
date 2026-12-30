package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Condition;

/** When or how often an ability can be activated. */
@Rule("602.5")
public sealed interface ActivationLimit {
    /** Only when its controller could cast a sorcery. */
    @Rule("602.5d")
    record AsSorcery() implements ActivationLimit {}

    /**
     * Only while a condition is true.
     *
     * @param condition the condition
     */
    @Rule("602.5e")
    record OnlyIf(Condition condition) implements ActivationLimit {
        public OnlyIf {
            requireNonNull(condition, "condition");
        }
    }

    /**
     * Only a number of times each turn.
     *
     * @param times how many times
     */
    @Rule("602.5b")
    record TimesEachTurn(int times) implements ActivationLimit {}
}
