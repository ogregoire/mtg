package be.imgn.mtg.carddata;

import java.util.Locale;

/** How the surface of a printed card is finished. One card of Scryfall exists in one or several finishes. */
public enum Finish {
    /** The normal finish. */
    NONFOIL,
    /** The traditional foil. */
    FOIL,
    /** The etched foil. */
    ETCHED;

    /**
     * Returns the finish that Scryfall names.
     *
     * @param code the word of Scryfall, such as {@code nonfoil}
     * @return the finish
     * @throws IllegalArgumentException if there is no such finish
     */
    public static Finish of(String code) {
        for (var finish : values()) {
            if (finish.code().equals(code)) {
                return finish;
            }
        }
        throw new IllegalArgumentException("Unknown finish: " + code);
    }

    /**
     * Returns the word of Scryfall for this finish.
     *
     * @return the word, in lower case
     */
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
