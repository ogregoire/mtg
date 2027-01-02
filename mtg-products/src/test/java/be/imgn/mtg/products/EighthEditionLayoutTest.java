package be.imgn.mtg.products;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.Rarity;
import be.imgn.mtg.fixtures.Fixtures;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * The runs of Eighth Edition are the runs of Onslaught with other cards: this builds them again from the template, and
 * compares them with the file of the booster. To change the runs, change the procedure in {@link SheetTemplate}, and
 * copy the runs that the failure shows into {@code 8ed.toml}.
 */
class EighthEditionLayoutTest {
    private static final String COLOURS = "WUBRG";

    private final BoosterProduct product = new BoosterCatalog(Fixtures.printSource("8ed")).product("8ed");
    private final SheetTemplate template = SheetTemplate.onslaught();

    /** Returns the colour of a card with one colour in its mana cost, and N for every other card. */
    private static String group(PrintData print) {
        var cost = Fixtures.card(print.name()).faces().getFirst().manaCost();
        var colours = COLOURS.chars()
                .filter(colour -> cost.indexOf(colour) >= 0)
                .mapToObj(colour -> String.valueOf((char) colour))
                .toList();
        return colours.size() == 1 ? colours.getFirst() : "N";
    }

    private static List<PrintData> prints(Rarity rarity) {
        return Fixtures.prints("8ed").stream()
                .filter(print -> print.booster() && print.finish() == Finish.NONFOIL && !print.isBasicLand())
                .filter(print -> print.rarity() == rarity)
                .toList();
    }

    private static String toml(String name, List<String> cards) {
        var lines = new StringBuilder("[[sheet.run]]\nname = \"" + name + "\"\ncards = [\n");
        for (var start = 0; start < cards.size(); start += 10) {
            lines.append(cards.subList(start, Math.min(start + 10, cards.size())).stream()
                    .map(card -> "\"" + card + "\"")
                    .collect(Collectors.joining(", ", "    ", ",\n")));
        }
        return lines.append("]\n").toString();
    }

    @Test
    void theRunsAreThoseOfOnslaughtWithTheCardsOfEighthEdition() {
        for (var rarity : List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE)) {
            var placed = template.place(rarity.code(), prints(rarity), EighthEditionLayoutTest::group);
            placed.forEach((name, cards) -> {
                var run = product.run(rarity.code() + " " + name).orElseThrow();
                assertThat(toml(
                                run.name(),
                                run.slots().stream()
                                        .map(PrintData::collectorNumber)
                                        .toList()))
                        .isEqualTo(toml(run.name(), cards));
            });
        }
    }

    @Test
    void aCardIsWhereACardOfItsColourIsInOnslaught() {
        for (var run : template.runs()) {
            var mine = product.run(run.rarity() + " " + run.name()).orElseThrow();
            assertThat(mine.slots()).hasSameSizeAs(run.cards());
            var different = 0;
            for (var slot = 0; slot < run.cards().size(); slot++) {
                // The same card of Onslaught is always the same card of Eighth Edition.
                var other = run.cards().lastIndexOf(run.cards().get(slot));
                assertThat(mine.slots().get(slot)).isEqualTo(mine.slots().get(other));
                different += group(mine.slots().get(slot)).equals(run.group(slot)) ? 0 : 1;
            }
            // Only the cards that Onslaught has too many of have another colour: its five common lands, three
            // uncommons and one rare of each colour, each of them twice or once in a run.
            var allowed = run.rarity().equals("common") ? (run.name().equals("D") ? 10 : 0) : 20;
            assertThat(different).as(run.name()).isLessThanOrEqualTo(allowed);
        }
    }

    @Test
    void theCommonRunsKeepTheCycleOfTheFiveColours() {
        for (var name : List.of("common AC", "common B", "common D")) {
            var slots = product.run(name).orElseThrow().slots();
            for (var slot = 0; slot < slots.size(); slot++) {
                assertThat(group(slots.get(slot))).isEqualTo(String.valueOf("BWRUG".charAt(slot % 5)));
            }
        }
    }
}
