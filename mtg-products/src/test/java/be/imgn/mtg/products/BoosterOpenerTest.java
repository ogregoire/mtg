package be.imgn.mtg.products;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.gaia.core.math.IntFraction;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BoosterOpenerTest {
    private static final int PACKS = 20_000;

    private final BoosterOpener opener = new BoosterOpener();

    private static PrintSheet.Unordered foils(Map<Integer, Integer> copies) {
        var content = new LinkedHashMap<PrintData, Integer>();
        copies.forEach((card, count) -> content.put(TestPrints.print(card, Finish.FOIL), count));
        return new PrintSheet.Unordered("foils", content);
    }

    /** A pack of three cards that follow each other in a run of six, with a foil in one pack of four. */
    private static BoosterProduct product(List<PrintData> run, IntFraction foilChance) {
        var variant = new PackVariant(1, List.of(new Take("run", 3)), List.of(new Take("run", 2)));
        return new BoosterProduct(
                "tst",
                "Test booster",
                "tst",
                List.of(
                        new PrintSheet.Sequenced("sheet", List.of(new PrintRun("run", run))),
                        foils(Map.of(1, 3, 2, 1))),
                List.of(new PackSlot("card", List.of(variant), Optional.of(new PackSlot.Foil("foils", 1)))),
                foilChance);
    }

    @Test
    void aRunGivesCardsThatFollowEachOtherAndStartsAgainAfterItsEnd() {
        var run = new PrintRun("run", TestPrints.prints(1, 6));

        assertThat(run.cut(1, 3)).extracting(PrintData::collectorNumber).containsExactly("2", "3", "4");
        assertThat(run.cut(4, 3)).extracting(PrintData::collectorNumber).containsExactly("5", "6", "1");
        assertThatThrownBy(() -> run.cut(0, 7)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPackIsCutFromEveryPlaceOfARunEquallyOften() {
        var product = product(TestPrints.prints(1, 6), IntFraction.ZERO);
        var random = new Random(1);
        var starts = new HashMap<String, Integer>();
        for (var pack = 0; pack < PACKS; pack++) {
            var cards = opener.open(product, random);
            assertThat(cards).hasSize(3);
            var first = Integer.parseInt(cards.getFirst().collectorNumber());
            assertThat(cards)
                    .extracting(PrintData::collectorNumber)
                    .containsExactly(
                            String.valueOf(first), String.valueOf(first % 6 + 1), String.valueOf((first + 1) % 6 + 1));
            starts.merge(cards.getFirst().collectorNumber(), 1, Integer::sum);
        }

        assertThat(starts).hasSize(6);
        assertThat(starts.values()).allMatch(count -> Math.abs(count - PACKS / 6) < PACKS / 60);
    }

    @Test
    void theSameGeneratorGivesTheSamePack() {
        var product = product(TestPrints.prints(1, 6), IntFraction.of(1, 4));

        assertThat(opener.open(product, new Random(42))).isEqualTo(opener.open(product, new Random(42)));
    }

    @Test
    void atMostOneFoilTakesThePlaceOfACardAndComesLast() {
        var product = product(TestPrints.prints(1, 6), IntFraction.of(1, 4));
        var random = new Random(2);
        var withFoil = 0;
        var heavyFoil = 0;
        var foilOfACardOfThePack = 0;
        for (var pack = 0; pack < PACKS; pack++) {
            var cards = opener.open(product, random);
            assertThat(cards).hasSize(3);
            assertThat(cards.subList(0, 2)).allMatch(card -> card.finish() == Finish.NONFOIL);
            var last = cards.getLast();
            if (last.finish() == Finish.FOIL) {
                withFoil++;
                heavyFoil += last.collectorNumber().equals("1") ? 1 : 0;
                foilOfACardOfThePack += cards.subList(0, 2).stream()
                                .anyMatch(card -> card.oracleId().equals(last.oracleId()))
                        ? 1
                        : 0;
            }
        }

        // A foil in one pack of four; on the sheet of the foils, the first card is three times and the second once.
        assertThat(withFoil).isBetween(PACKS / 4 - PACKS / 40, PACKS / 4 + PACKS / 40);
        assertThat(heavyFoil).isBetween(withFoil * 3 / 4 - withFoil / 20, withFoil * 3 / 4 + withFoil / 20);
        assertThat(foilOfACardOfThePack).isPositive();
    }

    @Test
    void theChancesOfTheFoilsAreExactAndAddUpToOne() {
        var chances = product(TestPrints.prints(1, 6), IntFraction.of(1, 4)).foilChances();

        assertThat(chances).containsEntry("", IntFraction.of(3, 4)).containsEntry("card", IntFraction.of(1, 4));
        assertThat(chances.values().stream().reduce(IntFraction.ZERO, IntFraction::plus))
                .isEqualTo(IntFraction.ONE);
    }

    @Test
    void cardsFromASheetWithoutOrderAreDifferentAndFollowTheirCopies() {
        var content = new LinkedHashMap<PrintData, Integer>();
        content.put(TestPrints.print(1, Finish.NONFOIL), 8);
        content.put(TestPrints.print(2, Finish.NONFOIL), 1);
        content.put(TestPrints.print(3, Finish.NONFOIL), 1);
        var sheet = new PrintSheet.Unordered("bag", content);
        var variant = new PackVariant(1, List.of(new Take("bag", 2)), List.of());
        var product = new BoosterProduct(
                "tst",
                "Test booster",
                "tst",
                List.of(sheet),
                List.of(new PackSlot("card", List.of(variant), Optional.empty())),
                IntFraction.ZERO);
        var random = new Random(3);
        var first = 0;
        for (var pack = 0; pack < PACKS; pack++) {
            var cards = opener.open(product, random);
            assertThat(new HashSet<>(cards)).hasSize(2);
            first += cards.getFirst().collectorNumber().equals("1") ? 1 : 0;
        }

        assertThat(sheet.content().count(TestPrints.print(1, Finish.NONFOIL))).isEqualTo(8);
        assertThat(first).isBetween(PACKS * 8 / 10 - PACKS / 50, PACKS * 8 / 10 + PACKS / 50);
    }

    @Test
    void aPackThatRepeatsACardIsCutAgain() {
        // The card 1 is twice in the run, two slots apart: a third of the packs would hold it twice.
        var run = List.of(
                TestPrints.print(1, Finish.NONFOIL),
                TestPrints.print(2, Finish.NONFOIL),
                TestPrints.print(1, Finish.NONFOIL),
                TestPrints.print(3, Finish.NONFOIL),
                TestPrints.print(4, Finish.NONFOIL),
                TestPrints.print(5, Finish.NONFOIL));
        var product = product(run, IntFraction.ZERO);
        var random = new Random(4);
        var starts = new HashMap<String, Integer>();
        for (var pack = 0; pack < PACKS; pack++) {
            var cards = opener.open(product, random);
            assertThat(cards.stream().map(PrintData::oracleId).distinct()).hasSize(3);
            starts.merge(cards.getFirst().collectorNumber() + cards.get(1).collectorNumber(), 1, Integer::sum);
        }

        // The five other packs keep equal shares.
        assertThat(starts).hasSize(5);
        assertThat(starts.values()).allMatch(count -> Math.abs(count - PACKS / 5) < PACKS / 50);
    }

    @Test
    void sheetsThatOnlyGiveRepeatedCardsFail() {
        var same = TestPrints.print(1, Finish.NONFOIL);
        var product = product(List.of(same, same, same), IntFraction.ZERO);

        assertThatThrownBy(() -> opener.open(product, new Random(5)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("repeated card");
    }

    @Test
    void aProductRefusesWhatItsSheetsCannotGive() {
        var run = TestPrints.prints(1, 2);

        assertThatThrownBy(() -> product(run, IntFraction.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fewer than 3");
        assertThatThrownBy(() -> product(TestPrints.prints(1, 6), IntFraction.of(3, 2)))
                .hasMessageContaining("between 0 and 1");
        assertThatThrownBy(() -> new PackSlot(
                        "card",
                        List.of(new PackVariant(1, List.of(new Take("run", 3)), List.of(new Take("run", 3)))),
                        Optional.of(new PackSlot.Foil("foils", 1))))
                .hasMessageContaining("one fewer with a foil");
        assertThatThrownBy(() -> new Take("run", -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
