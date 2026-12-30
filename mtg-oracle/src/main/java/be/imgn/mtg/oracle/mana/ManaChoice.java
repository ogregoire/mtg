package be.imgn.mtg.oracle.mana;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/** Which mana a player adds: a {@link ManaType}, or one type that the player chooses, for all of the mana. */
@Rule({"106.1", "106.4"})
public sealed interface ManaChoice permits ManaType, ManaChoice.OneOf, ManaChoice.AnyColor {
    /**
     * Returns the types that the player chooses one from.
     *
     * @return the types, without a choice if there is only one
     */
    List<ManaType> types();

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

    /** One of the five colors. */
    @Rule("106.1a")
    enum AnyColor implements ManaChoice {
        /** Mana of any one color. */
        ANY_ONE_COLOR;

        @Override
        public List<ManaType> types() {
            return List.of(ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN);
        }
    }
}
