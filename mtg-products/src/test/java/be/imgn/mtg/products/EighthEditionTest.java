package be.imgn.mtg.products;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.gaia.core.collect.HashMultiset;
import be.imgn.gaia.core.collect.Multiset;
import be.imgn.gaia.core.math.IntFraction;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.Rarity;
import be.imgn.mtg.fixtures.Fixtures;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The booster of Eighth Edition, built from the prints of the fixtures. */
class EighthEditionTest {
    private static final int PACKS = 33_000;
    private static final int BOXES = 300;

    private final BoosterCatalog catalog = new BoosterCatalog(Fixtures.printSource("8ed"));
    private final BoosterProduct product = catalog.product("8ED");

    private Multiset<PrintData> content(String... sheets) {
        Multiset<PrintData> content = HashMultiset.create();
        product.sheets().stream()
                .filter(sheet -> List.of(sheets).contains(sheet.name()))
                .forEach(sheet -> content.addAll(sheet.content()));
        return content;
    }

    private static long count(List<PrintData> cards, Predicate<PrintData> kind) {
        return cards.stream().filter(kind).count();
    }

    private static Predicate<PrintData> kind(Rarity rarity, boolean basicLand) {
        return print -> print.rarity() == rarity && print.isBasicLand() == basicLand;
    }

    @Test
    void theCatalogKnowsTheBooster() {
        assertThat(catalog.codes()).containsExactly("8ed");
        assertThat(product.name()).isEqualTo("Eighth Edition booster");
        assertThat(product.size()).isEqualTo(15);
        assertThat(product.boxSize()).isEqualTo(36);
        assertThat(catalog.find("zzz")).isEmpty();
        assertThatThrownBy(() -> catalog.product("zzz")).hasMessageContaining("The boosters are: 8ed");
    }

    @Test
    void theSheetsHoldEveryCardOfTheBoostersAndNoOther() {
        // Every common and uncommon is twice on its sheets, every rare once, in white-bordered normal prints.
        assertThat(content("commons 1", "commons 2").elementSet()).hasSize(110);
        assertThat(content("commons 1", "commons 2").entrySet()).allMatch(entry -> entry.count() == 2);
        assertThat(content("commons 1")).hasSize(110);
        assertThat(content("commons 2")).hasSize(110);
        assertThat(content("uncommons 1", "uncommons 2").elementSet()).hasSize(110);
        assertThat(content("uncommons 1", "uncommons 2").entrySet()).allMatch(entry -> entry.count() == 2);
        assertThat(content("rares")).hasSize(110);
        assertThat(content("rares").elementSet()).hasSize(110);
        assertThat(content("commons 1", "commons 2")).allMatch(kind(Rarity.COMMON, false));
        assertThat(content("uncommons 1", "uncommons 2")).allMatch(kind(Rarity.UNCOMMON, false));
        assertThat(content("rares")).allMatch(kind(Rarity.RARE, false));
        // The four versions of each of the five basic lands.
        assertThat(content("basic lands")).hasSize(20).allMatch(PrintData::isBasicLand);
        assertThat(content("basic lands").stream().map(PrintData::name).distinct())
                .containsExactlyInAnyOrder("Plains", "Island", "Swamp", "Mountain", "Forest");
        // The foils are prints of their own, with a black border.
        assertThat(content("foil commons")).hasSize(110).allMatch(kind(Rarity.COMMON, false));
        assertThat(content("foil uncommons")).hasSize(110).allMatch(kind(Rarity.UNCOMMON, false));
        assertThat(content("foil rares")).hasSize(110).allMatch(kind(Rarity.RARE, false));
        assertThat(content("foil basic lands")).hasSize(20).allMatch(PrintData::isBasicLand);

        var all = new HashSet<PrintData>();
        product.sheets().forEach(sheet -> all.addAll(sheet.content().elementSet()));
        var inBoosters =
                Fixtures.prints("8ed").stream().filter(PrintData::booster).toList();
        assertThat(all).containsExactlyInAnyOrderElementsOf(inBoosters).hasSize(700);
        assertThat(all)
                .allMatch(print -> print.borderColor().equals(print.finish() == Finish.FOIL ? "black" : "white"));
        // The cards of the fixed decks are in no booster.
        assertThat(Fixtures.prints("8ed")).hasSize(708);
        assertThat(all).noneMatch(print -> print.collectorNumber().startsWith("S"));
    }

    @Test
    void noRunHoldsACardTwiceWithinWhatAPackTakes() {
        for (var slot : product.slots()) {
            for (var variant : slot.variants()) {
                for (var take : variant.takes()) {
                    product.run(take.from()).ifPresent(run -> {
                        for (var start = 0; start < run.slots().size(); start++) {
                            assertThat(run.cut(start, take.count())).doesNotHaveDuplicates();
                        }
                    });
                }
            }
        }
    }

    @Test
    void theChancesOfTheFoilsAreOneCardInSeventy() {
        var chances = product.foilChances();

        assertThat(chances)
                .containsExactlyInAnyOrderEntriesOf(Map.of(
                        "", IntFraction.of(11, 14),
                        "common", IntFraction.of(10, 70),
                        "uncommon", IntFraction.of(3, 70),
                        "rare", IntFraction.of(1, 70),
                        "basic land", IntFraction.of(1, 70)));
        assertThat(chances.values().stream().reduce(IntFraction.ZERO, IntFraction::plus))
                .isEqualTo(IntFraction.ONE);
        assertThat(product.foilChance()).isEqualTo(IntFraction.of(15, 70));
    }

    @Test
    void everyPackHasFifteenCardsInOrderWithoutARepeatedCardAndAtMostOneFoil() {
        var opener = new BoosterOpener();
        var random = new Random(8);
        var foils = 0;
        for (var pack = 0; pack < PACKS; pack++) {
            foils += assertPack(opener.open(product, random));
        }

        // 3 packs of 14 have a foil.
        assertThat(foils).isBetween(PACKS * 3 / 14 - PACKS / 50, PACKS * 3 / 14 + PACKS / 50);
    }

    @Test
    void everyCardIsOpenedAsOftenAsItsSlotsSay() {
        var opener = new BoosterOpener();
        var random = new Random(2003);
        Multiset<PrintData> opened = HashMultiset.create();
        for (var pack = 0; pack < PACKS; pack++) {
            opened.addAll(opener.open(product, random));
        }

        // Every common is in 1 pack of 11, a little less when a foil takes its place; every uncommon in 3 of 110;
        // every rare in 1 of 110; every basic land print in 1 of 20.
        assertFrequency(opened, content("commons 1", "commons 2"), PACKS / 11, 15);
        assertFrequency(opened, content("uncommons 1", "uncommons 2"), PACKS * 3 / 110, 20);
        assertFrequency(opened, content("rares"), PACKS / 110, 30);
        assertFrequency(opened, content("basic lands"), PACKS / 20, 15);
        // One foil common in 7 packs, among 110.
        assertFrequency(opened, content("foil commons"), PACKS / 7 / 110, 50);
        assertThat(opened.elementSet())
                .filteredOn(print -> print.finish() == Finish.FOIL)
                .hasSizeGreaterThan(300);
    }

    /** Checks what every pack must be, and returns how many foils it holds. */
    private static int assertPack(List<PrintData> cards) {
        assertThat(cards).hasSize(15);
        var normal =
                cards.stream().filter(card -> card.finish() == Finish.NONFOIL).toList();
        assertThat(normal.stream().map(PrintData::oracleId)).doesNotHaveDuplicates();
        assertThat(normal.stream().map(PrintData::name)).doesNotHaveDuplicates();
        var foil = cards.stream().filter(card -> card.finish() == Finish.FOIL).toList();
        assertThat(foil.size()).isLessThanOrEqualTo(1);
        // With the foil, there are as many cards of each kind as without it.
        assertThat(count(cards, kind(Rarity.COMMON, false))).isEqualTo(10);
        assertThat(count(cards, kind(Rarity.UNCOMMON, false))).isEqualTo(3);
        assertThat(count(cards, kind(Rarity.RARE, false))).isEqualTo(1);
        assertThat(count(cards, PrintData::isBasicLand)).isEqualTo(1);
        // Commons, uncommons, the rare, the basic land, and the foil last.
        var order = normal.stream()
                .map(card -> card.isBasicLand()
                        ? 3
                        : List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE).indexOf(card.rarity()))
                .toList();
        assertThat(order).isSorted();
        if (!foil.isEmpty()) {
            assertThat(cards.getLast().finish()).isEqualTo(Finish.FOIL);
        }
        return foil.size();
    }

    private static List<PrintData> normal(List<List<PrintData>> packs, Predicate<PrintData> kind) {
        return packs.stream()
                .flatMap(List::stream)
                .filter(card -> card.finish() == Finish.NONFOIL)
                .filter(kind)
                .toList();
    }

    private List<PrintRun> runs() {
        return product.sheets().stream()
                .filter(PrintSheet.Sequenced.class::isInstance)
                .flatMap(sheet -> ((PrintSheet.Sequenced) sheet).runs().stream())
                .toList();
    }

    /** Checks that the cards that packs took from a run follow each other in the run, from one place. */
    private static void assertFollowsRun(PrintRun run, List<PrintData> taken) {
        var slots = run.slots();
        assertThat(taken).as(run.name()).isNotEmpty();
        assertThat(IntStream.range(0, slots.size())
                        .filter(start -> IntStream.range(0, taken.size())
                                .allMatch(index -> slots.get((start + index) % slots.size())
                                        .equals(taken.get(index)))))
                .as(
                        "%s: %s",
                        run.name(),
                        taken.stream().map(PrintData::collectorNumber).toList())
                .isNotEmpty();
    }

    @Test
    void everyPackOfABoxHasFifteenCardsWithoutARepeatedCardAndAtMostOneFoil() {
        var opener = new BoosterOpener();
        var random = new Random(36);
        var foils = 0;
        for (var box = 0; box < BOXES; box++) {
            var packs = opener.box(product, random).packs();
            assertThat(packs).hasSize(36);
            for (var pack : packs) {
                foils += assertPack(pack);
            }
        }

        // The foil stays a matter of each pack: 3 packs of 14 have one.
        var all = BOXES * 36;
        assertThat(foils).isBetween(all * 3 / 14 - all / 50, all * 3 / 14 + all / 50);
    }

    @Test
    void noRareIsTwiceInABox() {
        var opener = new BoosterOpener();
        var random = new Random(110);
        for (var box = 0; box < BOXES; box++) {
            var rares = normal(opener.box(product, random).packs(), kind(Rarity.RARE, false));

            // A pack with a foil rare has no other rare.
            assertThat(rares).hasSizeBetween(30, 36).doesNotHaveDuplicates();
        }
    }

    @Test
    void thePacksOfABoxTakeCardsThatFollowEachOtherInEveryRun() {
        var opener = new BoosterOpener();
        var random = new Random(60);
        var first = runs().getFirst();
        for (var count = 0; count < BOXES; count++) {
            var box = opener.box(product, random);

            // In the order in which they were cut, the 36 packs are 36 cuts that follow each other on every run.
            for (var run : runs()) {
                assertFollowsRun(run, normal(box.packs(), run.slots()::contains));
            }
            // A pack continues where the pack before it stopped.
            assertFollowsRun(first, normal(box.packs().subList(17, 19), first.slots()::contains));
            // The packs leave the box in another order, and put back in the order of the cut they are the same.
            var handedOut = box.handedOut();
            assertThat(handedOut).hasSize(36).containsExactlyInAnyOrderElementsOf(box.packs());
            var putBack = new ArrayList<>(box.packs());
            for (var place = 0; place < 36; place++) {
                putBack.set(box.order().get(place), handedOut.get(place));
            }
            assertThat(putBack).isEqualTo(box.packs());
        }
        assertThat(runs())
                .extracting(PrintRun::name)
                .containsExactly("common AC", "common B", "common D", "uncommon A", "uncommon B", "rare A", "rare B");
    }

    @Test
    void thePackThatLeavesABoxSaysNothingAboutTheNext() {
        var opener = new BoosterOpener();
        var random = new Random(35);
        var next = new int[36];
        for (var count = 0; count < 20 * BOXES; count++) {
            var order = opener.box(product, random).order();
            // Where the pack that follows the first cut pack out of the box was cut; none if that pack leaves last.
            var place = order.indexOf(0);
            if (place < 35) {
                next[order.get(place + 1)]++;
            }
        }

        // It is any of the 35 other packs as often, not the pack that was cut after it.
        assertThat(next[0]).isZero();
        assertThat(IntStream.range(1, 36).map(index -> next[index]))
                .allMatch(times -> Math.abs(times - 20 * BOXES / 36) < 20 * BOXES / 72);
    }

    @Test
    void aBoxStartsAtEveryPlaceOfARunEquallyOften() {
        var opener = new BoosterOpener();
        var random = new Random(50);
        var rareB = product.run("rare B").orElseThrow();
        Multiset<PrintData> firsts = HashMultiset.create();
        for (var box = 0; box < 20 * BOXES; box++) {
            normal(opener.box(product, random).packs(), rareB.slots()::contains).stream()
                    .findFirst()
                    .ifPresent(firsts::add);
        }

        assertThat(firsts.elementSet()).hasSize(50);
        assertThat(firsts.entrySet()).allMatch(entry -> Math.abs(entry.count() - 20 * BOXES / 50) < 20 * BOXES / 100);
    }

    @Test
    void noBasicLandPrintComesAgainInABoxBeforeAllWereUsed() {
        var opener = new BoosterOpener();
        var random = new Random(20);
        for (var box = 0; box < BOXES; box++) {
            var lands = normal(opener.box(product, random).packs(), PrintData::isBasicLand);

            // A pack with a foil basic land has no other basic land.
            assertThat(lands).hasSizeBetween(30, 36);
            assertThat(lands.subList(0, 20)).containsExactlyInAnyOrderElementsOf(content("basic lands"));
            assertThat(lands.subList(20, lands.size())).doesNotHaveDuplicates();
        }
    }

    @Test
    void aDraftTableOfEightPlayersWithThreePacksEachHasNoRareTwice() {
        var opener = new BoosterOpener();
        var random = new Random(8);
        for (var box = 0; box < BOXES; box++) {
            var packs = opener.box(product, random).handedOut();
            // The players take a pack each in turn, three times: the first 24 packs that leave the box.
            var table = IntStream.range(0, 8)
                    .mapToObj(player -> List.of(packs.get(player), packs.get(8 + player), packs.get(16 + player)))
                    .toList();

            assertThat(table.stream()
                            .flatMap(List::stream)
                            .flatMap(List::stream)
                            .filter(card -> card.finish() == Finish.NONFOIL)
                            .filter(kind(Rarity.RARE, false)))
                    .hasSizeBetween(20, 24)
                    .doesNotHaveDuplicates();
        }
    }

    @Test
    void everyCardIsInTheBoxesAsOftenAsItsSlotsSay() {
        var opener = new BoosterOpener();
        var random = new Random(2003);
        Multiset<PrintData> opened = HashMultiset.create();
        var packs = 0;
        while (packs < PACKS) {
            var box = opener.box(product, random);
            box.packs().forEach(opened::addAll);
            packs += box.packs().size();
        }

        // As for packs taken at random from the production: a box starts anywhere on each run.
        assertFrequency(opened, content("commons 1", "commons 2"), packs / 11, 15);
        assertFrequency(opened, content("uncommons 1", "uncommons 2"), packs * 3 / 110, 20);
        assertFrequency(opened, content("rares"), packs / 110, 30);
        assertFrequency(opened, content("basic lands"), packs / 20, 15);
        assertFrequency(opened, content("foil commons"), packs / 7 / 110, 50);
        assertThat(opened.elementSet())
                .filteredOn(print -> print.finish() == Finish.FOIL)
                .hasSizeGreaterThan(300);
    }

    private static void assertFrequency(
            Multiset<PrintData> opened, Multiset<PrintData> sheet, int expected, int percent) {
        for (var print : sheet.elementSet()) {
            assertThat(opened.count(print))
                    .as("%s %s", print.collectorNumber(), print.name())
                    .isBetween(expected * (100 - percent) / 100, expected * (100 + percent) / 100);
        }
    }
}
