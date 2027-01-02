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

    /** A pack of three cards that follow each other in a run, with a foil in some packs, in boxes of two packs. */
    private static BoosterProduct product(List<PrintData> run, IntFraction foilChance) {
        return product(run, foilChance, 2);
    }

    private static BoosterProduct product(List<PrintData> run, IntFraction foilChance, int boxSize) {
        var variant = new PackVariant(1, List.of(new Take("run", 3)), List.of(new Take("run", 2)));
        return new BoosterProduct(
                "tst",
                "Test booster",
                "tst",
                List.of(
                        new PrintSheet.Sequenced("sheet", List.of(new PrintRun("run", run))),
                        foils(Map.of(1, 3, 2, 1))),
                List.of(new PackSlot("card", List.of(variant), Optional.of(new PackSlot.Foil("foils", 1)))),
                foilChance,
                boxSize);
    }

    /** Packs of some cards from a sheet without a known order, which holds the cards 1 to 4 once. */
    private static BoosterProduct bagProduct(int cards, int boxSize) {
        var content = new LinkedHashMap<PrintData, Integer>();
        TestPrints.prints(1, 4).forEach(print -> content.put(print, 1));
        var variant = new PackVariant(1, List.of(new Take("bag", cards)), List.of());
        return new BoosterProduct(
                "tst",
                "Test booster",
                "tst",
                List.of(new PrintSheet.Unordered("bag", content)),
                List.of(new PackSlot("card", List.of(variant), Optional.empty())),
                IntFraction.ZERO,
                boxSize);
    }

    private static List<String> numbers(List<PrintData> cards) {
        return cards.stream().map(PrintData::collectorNumber).toList();
    }

    @Test
    void thePacksOfABoxFollowEachOtherOnARunAndStartAgainAfterItsEnd() {
        var product = product(TestPrints.prints(1, 7), IntFraction.ZERO, 5);
        var random = new Random(6);
        var starts = new HashSet<String>();
        for (var count = 0; count < 200; count++) {
            var box = opener.box(product, random);

            assertThat(box.product()).isEqualTo("tst");
            assertThat(box.packs()).hasSize(5).allMatch(pack -> pack.size() == 3);
            var cards = box.packs().stream().flatMap(List::stream).toList();
            var first = Integer.parseInt(cards.getFirst().collectorNumber());
            // 15 cards that follow each other in a run of 7: the whole run twice, and its first card a third time.
            for (var index = 0; index < cards.size(); index++) {
                assertThat(cards.get(index).collectorNumber()).isEqualTo(String.valueOf((first - 1 + index) % 7 + 1));
            }
            starts.add(cards.getFirst().collectorNumber());
        }

        // A box starts at any place of the run.
        assertThat(starts).hasSize(7);
    }

    @Test
    void thePacksLeaveABoxInAnOrderChosenAtRandom() {
        var product = product(TestPrints.prints(1, 9), IntFraction.ZERO, 3);
        var random = new Random(10);
        var orders = new HashMap<List<Integer>, Integer>();
        for (var count = 0; count < 6000; count++) {
            var box = opener.box(product, random);

            assertThat(box.order()).containsExactlyInAnyOrder(0, 1, 2);
            assertThat(box.handedOut())
                    .containsExactly(
                            box.packs().get(box.order().get(0)),
                            box.packs().get(box.order().get(1)),
                            box.packs().get(box.order().get(2)));
            orders.merge(box.order(), 1, Integer::sum);
        }

        // Each of the six orders of three packs, as often.
        assertThat(orders).hasSize(6);
        assertThat(orders.values()).allMatch(count -> Math.abs(count - 1000) < 150);
        assertThatThrownBy(() -> new BoosterBox("tst", List.of(List.of(), List.of()), List.of(0, 0)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("each pack once");
    }

    @Test
    void theSameGeneratorGivesTheSameBox() {
        var product = product(TestPrints.prints(1, 6), IntFraction.of(1, 4), 9);

        assertThat(opener.box(product, new Random(42))).isEqualTo(opener.box(product, new Random(42)));
        assertThat(opener.box(product, new Random(42))).isNotEqualTo(opener.box(product, new Random(43)));
    }

    @Test
    void aBoxUsesEveryCopyOfASheetWithoutOrderBeforeItRepeatsOne() {
        var random = new Random(7);
        for (var count = 0; count < 200; count++) {
            var packs = opener.box(bagProduct(1, 10), random).packs();

            var cards = packs.stream().flatMap(List::stream).toList();
            assertThat(numbers(cards.subList(0, 4))).containsExactlyInAnyOrder("1", "2", "3", "4");
            assertThat(numbers(cards.subList(4, 8))).containsExactlyInAnyOrder("1", "2", "3", "4");
            assertThat(numbers(cards.subList(8, 10))).doesNotHaveDuplicates();
        }
    }

    @Test
    void aPackOfABoxHoldsDifferentCardsOfASheetWithoutOrderEvenWhenItsCopiesRunOut() {
        var random = new Random(8);
        Map<String, Integer> firsts = new HashMap<>();
        for (var count = 0; count < 2000; count++) {
            var packs = opener.box(bagProduct(3, 4), random).packs();

            // Four packs of three use the four cards three times: the second pack takes the last of the first four.
            assertThat(packs).allSatisfy(pack -> assertThat(pack).hasSize(3).doesNotHaveDuplicates());
            var cards = packs.stream().flatMap(List::stream).toList();
            assertThat(numbers(cards.subList(0, 4))).containsExactlyInAnyOrder("1", "2", "3", "4");
            assertThat(numbers(cards)).containsOnly("1", "2", "3", "4");
            firsts.merge(cards.getFirst().collectorNumber(), 1, Integer::sum);
        }

        assertThat(firsts).hasSize(4);
        assertThat(firsts.values()).allMatch(count -> Math.abs(count - 500) < 100);
    }

    @Test
    void aBoxWithAPackThatRepeatsACardIsCutAgain() {
        // The card 1 is twice in the run, two slots apart: the pack from the first slot would hold it twice, and a
        // box of two packs holds that pack when it starts at the first slot or at the fourth.
        var run = List.of(
                TestPrints.print(1, Finish.NONFOIL),
                TestPrints.print(2, Finish.NONFOIL),
                TestPrints.print(1, Finish.NONFOIL),
                TestPrints.print(3, Finish.NONFOIL),
                TestPrints.print(4, Finish.NONFOIL),
                TestPrints.print(5, Finish.NONFOIL));
        var product = product(run, IntFraction.ZERO);
        var random = new Random(9);
        var boxes = new HashMap<List<String>, Integer>();
        for (var count = 0; count < 4000; count++) {
            var box = opener.box(product, random);
            assertThat(box.packs())
                    .hasSize(2)
                    .allSatisfy(pack ->
                            assertThat(pack.stream().map(PrintData::oracleId)).doesNotHaveDuplicates());
            boxes.merge(numbers(box.packs().getFirst()), 1, Integer::sum);
        }

        assertThat(boxes.keySet())
                .containsExactlyInAnyOrder(
                        List.of("2", "1", "3"), List.of("1", "3", "4"), List.of("4", "5", "1"), List.of("5", "1", "2"));
        assertThat(boxes.values()).allMatch(count -> Math.abs(count - 1000) < 150);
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
                IntFraction.ZERO,
                1);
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
        assertThatThrownBy(() -> opener.box(product, new Random(5)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no box without a repeated card");
    }

    @Test
    void aProductRefusesWhatItsSheetsCannotGive() {
        var run = TestPrints.prints(1, 2);

        assertThatThrownBy(() -> product(run, IntFraction.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fewer than 3");
        assertThatThrownBy(() -> product(TestPrints.prints(1, 6), IntFraction.of(3, 2)))
                .hasMessageContaining("between 0 and 1");
        assertThatThrownBy(() -> product(TestPrints.prints(1, 6), IntFraction.ZERO, 0))
                .hasMessageContaining("at least one pack");
        assertThatThrownBy(() -> new PackSlot(
                        "card",
                        List.of(new PackVariant(1, List.of(new Take("run", 3)), List.of(new Take("run", 3)))),
                        Optional.of(new PackSlot.Foil("foils", 1))))
                .hasMessageContaining("one fewer with a foil");
        assertThatThrownBy(() -> new Take("run", -1)).isInstanceOf(IllegalArgumentException.class);
    }
}
