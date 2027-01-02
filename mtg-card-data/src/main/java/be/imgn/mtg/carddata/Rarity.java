package be.imgn.mtg.carddata;

import java.util.Locale;

/** The rarity of a print. The same card can have another rarity in another set. */
public enum Rarity {
    /** Common, which the basic lands also are. */
    COMMON,
    /** Uncommon. */
    UNCOMMON,
    /** Rare. */
    RARE,
    /** Mythic rare. */
    MYTHIC,
    /** What Scryfall calls special, such as the cards of Time Spiral with the old frame. */
    SPECIAL,
    /** What Scryfall calls bonus, such as the most powerful cards of Vintage Masters. */
    BONUS;

    /**
     * Returns the rarity that Scryfall names.
     *
     * @param code the word of Scryfall, such as {@code common}
     * @return the rarity
     * @throws IllegalArgumentException if there is no such rarity
     */
    public static Rarity of(String code) {
        for (var rarity : values()) {
            if (rarity.code().equals(code)) {
                return rarity;
            }
        }
        throw new IllegalArgumentException("Unknown rarity: " + code);
    }

    /**
     * Returns the word of Scryfall for this rarity.
     *
     * @return the word, in lower case
     */
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
