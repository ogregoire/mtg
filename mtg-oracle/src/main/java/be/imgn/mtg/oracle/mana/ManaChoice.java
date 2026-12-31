package be.imgn.mtg.oracle.mana;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import java.util.List;

/** Which mana a player adds: a {@link ManaType}, or one type that the player chooses, for all of the mana. */
@Rule({"106.1", "106.4"})
public sealed interface ManaChoice
        permits ManaType, ManaChoice.OneOf, ManaChoice.AnyColor, ManaChoice.AnyColorProducibleBy {
    /**
     * One of several types, as in "{B} or {G}".
     *
     * @param types the types, in the order of the card
     */
    record OneOf(List<ManaType> types) implements ManaChoice {
        public OneOf {
            types = List.copyOf(types);
            checkArgument(types.size() > 1, "a choice needs several types");
        }
    }

    /**
     * One of the colors of mana that permanents could produce, as in "any color that a basic land you control could
     * produce".
     *
     * @param permanents the permanents
     */
    @Rule("106.7")
    record AnyColorProducibleBy(ObjectFilter permanents) implements ManaChoice {
        public AnyColorProducibleBy {
            requireNonNull(permanents, "permanents");
        }
    }

    /** One of the five colors. */
    @Rule("106.1a")
    enum AnyColor implements ManaChoice {
        /** Mana of any one color. */
        ANY_ONE_COLOR;

        /**
         * Returns the five colors.
         *
         * @return the types of mana
         */
        public List<ManaType> types() {
            return List.of(ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN);
        }
    }
}
