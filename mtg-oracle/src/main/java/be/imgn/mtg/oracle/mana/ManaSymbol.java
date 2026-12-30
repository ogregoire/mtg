package be.imgn.mtg.oracle.mana;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/**
 * A mana symbol in a cost. The rules list all of them, and only the numbers have no end, so all the others are enums. A
 * {@link ManaType} is the symbol for one mana of that type, such as {@code {W}} or {@code {C}}.
 */
@Rule({"107.4", "107.4a", "107.4c"})
public sealed interface ManaSymbol
        permits ManaType,
                ManaSymbol.Generic,
                ManaSymbol.Special,
                ManaSymbol.Hybrid,
                ManaSymbol.MonocoloredHybrid,
                ManaSymbol.Phyrexian {
    /**
     * Returns the colors of the symbol.
     *
     * @return the colors in the order of the symbol, or nothing for a colorless symbol
     */
    @Rule({"105.2", "202.2d"})
    List<Color> colors();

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

        @Override
        public List<Color> colors() {
            return List.of();
        }
    }

    /** The symbols that stand alone. */
    enum Special implements ManaSymbol {
        /** The variable symbol {@code {X}}. */
        @Rule({"107.3", "107.4b"})
        X,
        /** One mana of any type from a snow source: {@code {S}}. */
        @Rule("107.4h")
        SNOW_MANA;

        @Override
        public List<Color> colors() {
            return List.of();
        }
    }

    /** One mana of either of two colors. */
    @Rule("107.4e")
    enum Hybrid implements ManaSymbol {
        /** {@code {W/U}}. */
        WHITE_OR_BLUE(Color.WHITE, Color.BLUE),
        /** {@code {W/B}}. */
        WHITE_OR_BLACK(Color.WHITE, Color.BLACK),
        /** {@code {U/B}}. */
        BLUE_OR_BLACK(Color.BLUE, Color.BLACK),
        /** {@code {U/R}}. */
        BLUE_OR_RED(Color.BLUE, Color.RED),
        /** {@code {B/R}}. */
        BLACK_OR_RED(Color.BLACK, Color.RED),
        /** {@code {B/G}}. */
        BLACK_OR_GREEN(Color.BLACK, Color.GREEN),
        /** {@code {R/G}}. */
        RED_OR_GREEN(Color.RED, Color.GREEN),
        /** {@code {R/W}}. */
        RED_OR_WHITE(Color.RED, Color.WHITE),
        /** {@code {G/W}}. */
        GREEN_OR_WHITE(Color.GREEN, Color.WHITE),
        /** {@code {G/U}}. */
        GREEN_OR_BLUE(Color.GREEN, Color.BLUE);

        // List.of is immutable, which its type does not tell.
        @SuppressWarnings("ImmutableEnumChecker")
        private final List<Color> colors;

        Hybrid(Color... colors) {
            this.colors = List.of(colors);
        }

        @Override
        public List<Color> colors() {
            return colors;
        }
    }

    /** One mana of a color, or either two mana of any type or one colorless mana. */
    @Rule("107.4e")
    enum MonocoloredHybrid implements ManaSymbol {
        /** {@code {2/W}}. */
        TWO_OR_WHITE(true, Color.WHITE),
        /** {@code {2/U}}. */
        TWO_OR_BLUE(true, Color.BLUE),
        /** {@code {2/B}}. */
        TWO_OR_BLACK(true, Color.BLACK),
        /** {@code {2/R}}. */
        TWO_OR_RED(true, Color.RED),
        /** {@code {2/G}}. */
        TWO_OR_GREEN(true, Color.GREEN),
        /** {@code {C/W}}. */
        COLORLESS_OR_WHITE(false, Color.WHITE),
        /** {@code {C/U}}. */
        COLORLESS_OR_BLUE(false, Color.BLUE),
        /** {@code {C/B}}. */
        COLORLESS_OR_BLACK(false, Color.BLACK),
        /** {@code {C/R}}. */
        COLORLESS_OR_RED(false, Color.RED),
        /** {@code {C/G}}. */
        COLORLESS_OR_GREEN(false, Color.GREEN);

        private final boolean hasGenericHalf;

        // List.of is immutable, which its type does not tell.
        @SuppressWarnings("ImmutableEnumChecker")
        private final List<Color> colors;

        MonocoloredHybrid(boolean hasGenericHalf, Color... colors) {
            this.hasGenericHalf = hasGenericHalf;
            this.colors = List.of(colors);
        }

        @Override
        public List<Color> colors() {
            return colors;
        }

        /**
         * Returns the half without a color.
         *
         * @return what can be paid instead of the color
         */
        public ManaSymbol other() {
            return hasGenericHalf ? new Generic(2) : ManaType.COLORLESS;
        }
    }

    /** One mana of one of the colors, or 2 life. */
    @Rule("107.4f")
    enum Phyrexian implements ManaSymbol {
        /** {@code {W/P}}. */
        PHYREXIAN_WHITE(Color.WHITE),
        /** {@code {U/P}}. */
        PHYREXIAN_BLUE(Color.BLUE),
        /** {@code {B/P}}. */
        PHYREXIAN_BLACK(Color.BLACK),
        /** {@code {R/P}}. */
        PHYREXIAN_RED(Color.RED),
        /** {@code {G/P}}. */
        PHYREXIAN_GREEN(Color.GREEN),
        /** {@code {W/U/P}}. */
        PHYREXIAN_WHITE_OR_BLUE(Color.WHITE, Color.BLUE),
        /** {@code {W/B/P}}. */
        PHYREXIAN_WHITE_OR_BLACK(Color.WHITE, Color.BLACK),
        /** {@code {U/B/P}}. */
        PHYREXIAN_BLUE_OR_BLACK(Color.BLUE, Color.BLACK),
        /** {@code {U/R/P}}. */
        PHYREXIAN_BLUE_OR_RED(Color.BLUE, Color.RED),
        /** {@code {B/R/P}}. */
        PHYREXIAN_BLACK_OR_RED(Color.BLACK, Color.RED),
        /** {@code {B/G/P}}. */
        PHYREXIAN_BLACK_OR_GREEN(Color.BLACK, Color.GREEN),
        /** {@code {R/G/P}}. */
        PHYREXIAN_RED_OR_GREEN(Color.RED, Color.GREEN),
        /** {@code {R/W/P}}. */
        PHYREXIAN_RED_OR_WHITE(Color.RED, Color.WHITE),
        /** {@code {G/W/P}}. */
        PHYREXIAN_GREEN_OR_WHITE(Color.GREEN, Color.WHITE),
        /** {@code {G/U/P}}. */
        PHYREXIAN_GREEN_OR_BLUE(Color.GREEN, Color.BLUE);

        // List.of is immutable, which its type does not tell.
        @SuppressWarnings("ImmutableEnumChecker")
        private final List<Color> colors;

        Phyrexian(Color... colors) {
            this.colors = List.of(colors);
        }

        @Override
        public List<Color> colors() {
            return colors;
        }
    }
}
