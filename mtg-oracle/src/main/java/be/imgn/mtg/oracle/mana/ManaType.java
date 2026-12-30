package be.imgn.mtg.oracle.mana;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The six types of mana: the five colors, and colorless. */
@Rule("106.1b")
public enum ManaType {
    /** White mana. */
    WHITE,
    /** Blue mana. */
    BLUE,
    /** Black mana. */
    BLACK,
    /** Red mana. */
    RED,
    /** Green mana. */
    GREEN,
    /** Colorless mana. */
    COLORLESS;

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

    /**
     * Returns the colors of this type of mana.
     *
     * @return its color, or nothing for colorless mana
     */
    public Set<Color> colors() {
        return switch (this) {
            case WHITE -> Set.of(Color.WHITE);
            case BLUE -> Set.of(Color.BLUE);
            case BLACK -> Set.of(Color.BLACK);
            case RED -> Set.of(Color.RED);
            case GREEN -> Set.of(Color.GREEN);
            case COLORLESS -> Set.of();
        };
    }
}
