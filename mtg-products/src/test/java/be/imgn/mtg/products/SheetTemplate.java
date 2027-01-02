package be.imgn.mtg.products;

import be.imgn.mtg.carddata.PrintData;
import be.imgn.toml.Toml;
import be.imgn.toml.TomlInteger;
import be.imgn.toml.TomlTable;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Puts the cards of a set on the runs of another set of the same size, whose runs are known. It is how the runs of
 * Eighth Edition were made from those of Onslaught, and {@code docs/decisions.md} describes it:
 *
 * <ol>
 *   <li>A card belongs to a group: one of the five colours, or {@code N} for an artifact, a land or any other card.
 *   <li>For each rarity, the cards of the template are listed in the order of the runs, and in a run by their first
 *       slot.
 *   <li>Where the template has more cards of a group than the set, some of them change group. Of the {@code k} cards of
 *       the {@code i}-th colour (W, U, B, R, G from 0; N counts as the first), of which {@code e} are too many, those
 *       are the cards {@code (5j + i) * k / (5e)} for {@code j} from 0, rounded down and counted from 0, so that they
 *       are spread over the runs. Such a card joins the only group that lacks cards; when several groups lack cards,
 *       the group of the card five slots before its first slot, which is the colour whose turn it is in the cycle of
 *       colours of the run.
 *   <li>The cards of the set, by collector number, take the places of the cards of their group in that order. A card is
 *       therefore as many times in a run as the card of the template, and as far from its other copy.
 * </ol>
 */
final class SheetTemplate {
    private static final String COLOURS = "WUBRG";
    private static final String OTHER = "N";
    private static final int CYCLE = COLOURS.length();

    private final List<Run> runs;

    private SheetTemplate(List<Run> runs) {
        this.runs = runs;
    }

    /** Reads the runs of Onslaught. */
    static SheetTemplate onslaught() {
        try (var resource = SheetTemplate.class.getResourceAsStream("onslaught-runs.toml")) {
            if (resource == null) {
                throw new IllegalStateException("onslaught-runs.toml is missing");
            }
            var root = Toml.parse(new String(resource.readAllBytes(), StandardCharsets.UTF_8))
                    .root();
            var runs = new ArrayList<Run>();
            for (var value : root.getArray("run").values()) {
                var table = (TomlTable) value;
                var cards = table.getArray("cards").values().stream()
                        .map(card -> String.valueOf(((TomlInteger) card).value()))
                        .toList();
                var colours = table.getString("colours").replaceAll("\\s", "");
                runs.add(new Run(table.getString("rarity"), table.getString("name"), cards, colours));
            }
            return new SheetTemplate(runs);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Returns the runs, each with its rarity and its name. */
    List<Run> runs() {
        return runs;
    }

    /**
     * Puts the cards of a rarity on the runs of that rarity.
     *
     * @param rarity the rarity, as the template names it
     * @param prints the prints of that rarity, once each
     * @param group the group of a print: W, U, B, R, G or N
     * @return the collector numbers of each run, by the name of the run
     */
    Map<String, List<String>> place(String rarity, List<PrintData> prints, Function<PrintData, String> group) {
        var mine = runs.stream().filter(run -> run.rarity().equals(rarity)).toList();
        var places = places(mine);
        var bySet = new LinkedHashMap<String, List<PrintData>>();
        (COLOURS + OTHER).chars().forEach(letter -> bySet.put(String.valueOf((char) letter), new ArrayList<>()));
        prints.stream()
                .sorted(PrintData.ORDER)
                .forEach(print -> bySet.computeIfAbsent(group.apply(print), unknown -> new ArrayList<>())
                        .add(print));
        change(places, bySet);

        var next = new HashMap<String, Integer>();
        var replacement = new HashMap<String, String>();
        for (var place : places) {
            var index = next.merge(place.group, 1, Integer::sum) - 1;
            replacement.put(
                    place.card,
                    bySet.getOrDefault(place.group, List.of()).get(index).collectorNumber());
        }
        var placed = new LinkedHashMap<String, List<String>>();
        for (var run : mine) {
            placed.put(run.name(), run.cards().stream().map(replacement::get).toList());
        }
        return placed;
    }

    /** Lists the cards of the template in the order of the runs, and in a run by their first slot. */
    private static List<Place> places(List<Run> runs) {
        var places = new ArrayList<Place>();
        for (var run : runs) {
            var seen = new ArrayList<String>();
            for (var slot = 0; slot < run.cards().size(); slot++) {
                var card = run.cards().get(slot);
                if (!seen.contains(card)) {
                    seen.add(card);
                    places.add(new Place(run, slot, card, run.group(slot)));
                }
            }
        }
        return places;
    }

    /** Changes the group of the cards of the template that the set has no cards for. */
    private static void change(List<Place> places, Map<String, List<PrintData>> bySet) {
        var lacking = new LinkedHashMap<String, Integer>();
        for (var group : bySet.keySet()) {
            var missing = bySet.get(group).size() - count(places, group);
            if (missing > 0) {
                lacking.put(group, missing);
            }
        }
        var only = lacking.size() == 1 ? lacking.keySet().iterator().next() : "";
        for (var group : bySet.keySet()) {
            var cards =
                    places.stream().filter(place -> place.group.equals(group)).toList();
            var tooMany = cards.size() - bySet.get(group).size();
            var colour = Math.max(COLOURS.indexOf(group), 0);
            for (var j = 0; j < tooMany; j++) {
                var place = cards.get((CYCLE * j + colour) * cards.size() / (CYCLE * tooMany));
                var joined = only.isEmpty() ? place.run.group(place.slot - CYCLE) : only;
                if (lacking.merge(joined, -1, Integer::sum) < 0) {
                    throw new IllegalStateException("The set has no card left for the group " + joined);
                }
                place.group = joined;
            }
        }
        if (lacking.values().stream().anyMatch(missing -> missing != 0)) {
            throw new IllegalStateException("The set and the template do not have as many cards: " + lacking);
        }
    }

    private static int count(List<Place> places, String group) {
        return (int) places.stream().filter(place -> place.group.equals(group)).count();
    }

    /**
     * A run of the template.
     *
     * @param rarity the rarity of its cards
     * @param name the name, such as {@code AC}
     * @param cards the collector numbers, in order
     * @param colours one letter for each slot
     */
    record Run(String rarity, String name, List<String> cards, String colours) {
        /** Returns the group of the card of a slot, which may be before the first slot or after the last. */
        String group(int slot) {
            var letter = colours.charAt(Math.floorMod(slot, colours.length()));
            return COLOURS.indexOf(letter) < 0 ? OTHER : String.valueOf(letter);
        }
    }

    /** A card of the template, where it first is, and the group of the card that takes its place. */
    private static final class Place {
        private final Run run;
        private final int slot;
        private final String card;
        private String group;

        Place(Run run, int slot, String card, String group) {
            this.run = run;
            this.slot = slot;
            this.card = card;
            this.group = group;
        }
    }
}
