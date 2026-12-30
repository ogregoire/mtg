package be.imgn.mtg.fixtures;

import be.imgn.json.JsonParser;
import be.imgn.mtg.carddata.CardData;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.text.Normalizer;
import java.util.Locale;

/** Reads the fixtures. They are written by {@code ./mtg db fixtures}, and never by hand. */
public final class Fixtures {
    private Fixtures() {}

    /**
     * Returns the data of a card.
     *
     * @param name the full name of the card
     * @return its data
     * @throws IllegalArgumentException if there is no fixture of this card
     * @throws UncheckedIOException if it cannot be read
     */
    public static CardData card(String name) {
        try (var resource = Fixtures.class.getResourceAsStream(fileName(name))) {
            if (resource == null) {
                throw new IllegalArgumentException(
                        "There is no fixture of \"%s\". Create it with ./mtg db fixtures \"%s\"".formatted(name, name));
            }
            return new JsonParser().parseAs(CardData.class, resource.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the name of the file of a card. */
    static String fileName(String name) {
        var words = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("[\\p{M}'’]", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        return words + ".json";
    }
}
