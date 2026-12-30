package be.imgn.mtg.db;

import java.util.Locale;

/** Whether decks of a format can contain a card. */
public enum Legality {
    /** Decks can contain it, in the usual number. */
    LEGAL,
    /** Decks can contain it once. */
    RESTRICTED,
    /** It would be legal, but it is banned. */
    BANNED,
    /** It is not a part of the format. */
    NOT_LEGAL;

    /** Reads the name that Scryfall gives to a legality. */
    static Legality of(String name) {
        return valueOf(name.toUpperCase(Locale.ROOT));
    }

    /** Returns the name that Scryfall gives to it, which the database contains. */
    String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
