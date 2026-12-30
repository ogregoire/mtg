package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;
import java.util.List;

/** The six types of mana: the five colors, and colorless. Each of them is also a symbol in costs. */
@Rule({"106.1b", "107.4a", "107.4c"})
public enum ManaType implements ManaSymbol, ManaChoice {
    /** White mana. */
    WHITE(Color.WHITE),
    /** Blue mana. */
    BLUE(Color.BLUE),
    /** Black mana. */
    BLACK(Color.BLACK),
    /** Red mana. */
    RED(Color.RED),
    /** Green mana. */
    GREEN(Color.GREEN),
    /** Colorless mana. */
    COLORLESS();

    // List.of is immutable, which its type does not tell.
    @SuppressWarnings("ImmutableEnumChecker")
    private final List<Color> colors;

    ManaType(Color... colors) {
        this.colors = List.of(colors);
    }

    /**
     * Returns the type of mana that has a color.
     *
     * @param color the color
     * @return the type of mana of that color
     */
    public static ManaType of(Color color) {
        return switch (color) {
            case WHITE -> WHITE;
            case BLUE -> BLUE;
            case BLACK -> BLACK;
            case RED -> RED;
            case GREEN -> GREEN;
        };
    }

    @Override
    public List<Color> colors() {
        return colors;
    }

    @Override
    public List<ManaType> types() {
        return List.of(this);
    }
}
