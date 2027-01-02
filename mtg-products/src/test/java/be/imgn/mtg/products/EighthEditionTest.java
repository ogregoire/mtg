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
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

/** The booster of Eighth Edition, built from the prints of the fixtures. */
class EighthEditionTest {
    private static final int PACKS = 33_000;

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
            var cards = opener.open(product, random);
            assertThat(cards).hasSize(15);
            var normal = cards.stream()
                    .filter(card -> card.finish() == Finish.NONFOIL)
                    .toList();
            assertThat(normal.stream().map(PrintData::oracleId)).doesNotHaveDuplicates();
            assertThat(normal.stream().map(PrintData::name)).doesNotHaveDuplicates();
            var foil =
                    cards.stream().filter(card -> card.finish() == Finish.FOIL).toList();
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
                            : List.of(Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE)
                                    .indexOf(card.rarity()))
                    .toList();
            assertThat(order).isSorted();
            if (!foil.isEmpty()) {
                foils++;
                assertThat(cards.getLast().finish()).isEqualTo(Finish.FOIL);
            }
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

    private static void assertFrequency(
            Multiset<PrintData> opened, Multiset<PrintData> sheet, int expected, int percent) {
        for (var print : sheet.elementSet()) {
            assertThat(opened.count(print))
                    .as("%s %s", print.collectorNumber(), print.name())
                    .isBetween(expected * (100 - percent) / 100, expected * (100 + percent) / 100);
        }
    }
}
