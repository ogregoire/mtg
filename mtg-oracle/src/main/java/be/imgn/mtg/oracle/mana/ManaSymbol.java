package be.imgn.mtg.oracle.mana;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** A mana symbol in a cost. */
@Rule("107.4")
public sealed interface ManaSymbol {
    /**
     * Mana of any type, such as {@code {2}}.
     *
     * @param amount how much mana
     */
    @Rule("107.4b")
    record Generic(int amount) implements ManaSymbol {
        public Generic {
            checkArgument(amount >= 0, "amount must not be negative");
        }
    }

    /** The variable symbol {@code {X}}. */
    @Rule({"107.3", "107.4b"})
    record Variable() implements ManaSymbol {}

    /**
     * One mana of one type, such as {@code {W}} or {@code {C}}.
     *
     * @param type the type of the mana
     */
    @Rule({"107.4a", "107.4c"})
    record Typed(ManaType type) implements ManaSymbol {
        public Typed {
            requireNonNull(type, "type");
        }
    }

    /**
     * One mana of either of two types, such as {@code {W/U}} or {@code {C/W}}.
     *
     * @param first the first half
     * @param second the second half
     */
    @Rule("107.4e")
    record Hybrid(ManaType first, ManaType second) implements ManaSymbol {
        public Hybrid {
            requireNonNull(first, "first");
            requireNonNull(second, "second");
            checkArgument(first != second, "the halves must differ");
        }
    }

    /**
     * Mana of any type, or one mana of a color, such as {@code {2/W}}.
     *
     * @param amount the amount of generic mana
     * @param color the color of the other half
     */
    @Rule("107.4e")
    record GenericHybrid(int amount, Color color) implements ManaSymbol {
        public GenericHybrid {
            requireNonNull(color, "color");
        }
    }

    /**
     * One mana of one of the colors, or 2 life, such as {@code {W/P}} or {@code {W/U/P}}.
     *
     * @param colors the one or two colors
     */
    @Rule("107.4f")
    record Phyrexian(Set<Color> colors) implements ManaSymbol {
        public Phyrexian {
            colors = setCopy(colors);
            checkArgument(colors.size() == 1 || colors.size() == 2, "one or two colors");
        }
    }

    /** One mana of any type from a snow source: {@code {S}}. */
    @Rule("107.4h")
    record Snow() implements ManaSymbol {}
}
