package be.imgn.mtg.fixtures;

import be.imgn.json.JsonParser;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.PrintSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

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

    /**
     * Returns all the prints of a set, in every finish, including those that are not in its boosters.
     *
     * @param set the code of the set, whatever the case
     * @return the prints, in {@link PrintData#ORDER}
     * @throws IllegalArgumentException if there is no fixture of this set
     * @throws UncheckedIOException if it cannot be read
     */
    public static List<PrintData> prints(String set) {
        try (var resource = Fixtures.class.getResourceAsStream(printsFileName(set))) {
            if (resource == null) {
                throw new IllegalArgumentException(
                        "There is no fixture of the prints of \"%s\". Create it with ./mtg db fixtures -s %s"
                                .formatted(set, set));
            }
            var parser = new JsonParser();
            return new String(resource.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .map(line -> parser.parseAs(PrintData.class, line))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Returns the prints of the fixtures as a source, for what reads them from the database outside tests.
     *
     * @param sets the codes of the sets that it knows
     * @return the source
     */
    public static PrintSource printSource(String... sets) {
        var known =
                List.of(sets).stream().map(set -> set.toLowerCase(Locale.ROOT)).toList();
        return new PrintSource() {
            @Override
            public List<PrintData> prints(String set) {
                var code = set.toLowerCase(Locale.ROOT);
                return known.contains(code) ? Fixtures.prints(code) : List.of();
            }

            @Override
            public Optional<PrintData> print(PrintId id) {
                return known.stream()
                        .flatMap(set -> Fixtures.prints(set).stream())
                        .filter(print -> print.id().equals(id))
                        .findFirst();
            }
        };
    }

    /** Returns the name of the file of the prints of a set. */
    static String printsFileName(String set) {
        return "prints/" + set.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "") + ".jsonl";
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
