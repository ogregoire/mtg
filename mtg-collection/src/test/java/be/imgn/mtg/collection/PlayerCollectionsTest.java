package be.imgn.mtg.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.gaia.core.collect.HashMultiset;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.Rarity;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerCollectionsTest {
    private static final PlayerId ANNA = new PlayerId("Anna");
    private static final PlayerId BEN = new PlayerId("Ben");
    private static final PrintId OWNED = new PrintId(new UUID(1, 2), Finish.NONFOIL);

    private Path file = Path.of("");
    private Path temporary = Path.of("");

    @BeforeEach
    void setUp(@TempDir Path directory) {
        file = directory.resolve("collection").resolve("collection.db");
        temporary = directory.resolve("tmp");
    }

    private CollectionStore store() {
        return new CollectionStore(file, temporary);
    }

    private static BoosterCatalog catalog() {
        return new BoosterCatalog(Fixtures.printSource("8ed"));
    }

    private PlayerCollections collections(long seed) {
        return new PlayerCollections(store(), catalog(), new BoosterOpener(), new Random(seed));
    }

    @Test
    void aNewPlayerHasNothingAndNoFileIsCreatedToSeeThat() {
        var collections = collections(1);

        assertThat(collections.unopened(ANNA)).isEmpty();
        assertThat(collections.inventory(ANNA)).isEmpty();
        assertThat(file).doesNotExist();
    }

    @Test
    void anAcquiredBoosterStaysUnopened() {
        var collections = collections(1);

        var first = collections.acquire(ANNA, "8ED");
        var second = collections.acquire(ANNA, "8ed");

        assertThat(first.product()).isEqualTo("8ed");
        assertThat(collections.unopened(ANNA)).containsExactly(first, second);
        assertThat(collections.inventory(ANNA)).isEmpty();
        assertThatThrownBy(() -> collections.acquire(ANNA, "zzz")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void openingABoosterPutsItsCardsInTheInventory() {
        var collections = collections(7);
        var booster = collections.acquire(ANNA, "8ed");
        var other = collections.acquire(ANNA, "8ed");

        var opened = collections.open(ANNA, booster.id());

        assertThat(opened.booster()).isEqualTo(booster);
        assertThat(opened.cards()).hasSize(15);
        assertThat(collections.unopened(ANNA)).containsExactly(other);
        assertThat(collections.inventory(ANNA))
                .hasSize(15)
                .isEqualTo(HashMultiset.create(
                        opened.cards().stream().map(PrintData::id).toList()));
    }

    @Test
    void theCardsOfABoosterAreFixedWhenItsBoxIsCutAndOpeningCannotChangeThem() {
        var booster = collections(1).acquire(ANNA, "8ed");
        var otherFile = new CollectionStore(file.resolveSibling("other.db"), temporary);
        var sameBooster =
                new PlayerCollections(otherFile, catalog(), new BoosterOpener(), new Random(1)).acquire(ANNA, "8ed");

        var opened = collections(11).open(ANNA, booster.id());
        var openedWithOtherLuck = new PlayerCollections(otherFile, catalog(), new BoosterOpener(), new Random(12))
                .open(ANNA, sameBooster.id());

        assertThat(sameBooster).isEqualTo(booster);
        assertThat(opened.cards()).hasSize(15).isEqualTo(openedWithOtherLuck.cards());
    }

    @Test
    void theBoostersOfABoxAreItsPacksInTheOrderInWhichTheyLeaveIt() {
        var box = new BoosterOpener().box(catalog().product("8ed"), new Random(21));
        var collections = collections(21);
        var boosters = new ArrayList<UnopenedBooster>();
        for (var pack = 0; pack < 36; pack++) {
            boosters.add(collections.acquire(pack % 2 == 0 ? ANNA : BEN, "8ed"));
        }

        // Opened in another order than they were acquired, by a service with other luck.
        var opened = new HashMap<Integer, List<PrintData>>();
        for (var booster : boosters.reversed()) {
            var place = booster.place().orElseThrow();
            opened.put(
                    place.pack(),
                    collections(99)
                            .open(place.pack() % 2 == 1 ? ANNA : BEN, booster.id())
                            .cards());
        }

        assertThat(boosters.stream()
                        .map(booster -> booster.place().orElseThrow().box())
                        .distinct())
                .hasSize(1);
        assertThat(boosters.stream()
                        .map(booster -> booster.place().orElseThrow().pack()))
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 36).boxed().toList());
        for (var pack = 1; pack <= 36; pack++) {
            assertThat(opened.get(pack)).isEqualTo(box.handedOut().get(pack - 1));
        }
        // Together they are the 36 packs that were cut one after the other, in another order.
        assertThat(opened.values()).containsExactlyInAnyOrderElementsOf(box.packs());
        assertThat(box.handedOut()).isNotEqualTo(box.packs());
    }

    @Test
    void playersWhoAcquireInTurnGetDifferentPacksOfTheSameBox() {
        var collections = collections(22);

        var first = collections.acquire(ANNA, "8ed");
        var second = collections.acquire(BEN, "8ed");
        var third = collections.acquire(ANNA, "8ed");
        var fourth = collections.acquire(BEN, "8ed");

        var box = first.place().orElseThrow().box();
        assertThat(List.of(first, second, third, fourth))
                .extracting(booster -> booster.place().orElseThrow())
                .containsExactly(
                        new BoxPlace(box, 1), new BoxPlace(box, 2), new BoxPlace(box, 3), new BoxPlace(box, 4));
        assertThat(collections.unopened(ANNA)).containsExactly(first, third);
        assertThat(collections.unopened(BEN)).containsExactly(second, fourth);
        var rares = new ArrayList<PrintData>();
        rares.addAll(rares(collections.open(ANNA, first.id()).cards()));
        rares.addAll(rares(collections.open(BEN, second.id()).cards()));
        rares.addAll(rares(collections.open(ANNA, third.id()).cards()));
        rares.addAll(rares(collections.open(BEN, fourth.id()).cards()));
        assertThat(rares).isNotEmpty().doesNotHaveDuplicates();
    }

    private static List<PrintData> rares(List<PrintData> cards) {
        return cards.stream()
                .filter(card -> card.finish() == Finish.NONFOIL && card.rarity() == Rarity.RARE)
                .toList();
    }

    @Test
    void aNewBoxStartsAfterTheLastPackOfABox() {
        var collections = collections(23);
        assertThat(collections.supply("8ED")).isEmpty();
        assertThat(file).doesNotExist();

        var first = collections.acquire(ANNA, "8ed").place().orElseThrow();
        assertThat(collections.supply("8ED")).contains(new BoxSupply("8ed", first.box(), 36, 35));
        for (var pack = 2; pack <= 36; pack++) {
            assertThat(collections.acquire(ANNA, "8ed").place()).contains(new BoxPlace(first.box(), pack));
        }
        assertThat(collections.supply("8ed")).contains(new BoxSupply("8ed", first.box(), 36, 0));

        var next = collections.acquire(BEN, "8ed").place().orElseThrow();

        assertThat(next.box()).isNotEqualTo(first.box());
        assertThat(next.pack()).isEqualTo(1);
        assertThat(collections.supply("8ed")).contains(new BoxSupply("8ed", next.box(), 36, 35));
        assertThatThrownBy(() -> collections.supply("zzz")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BoxPlace(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aDraftTableOfEightPlayersWithThreePacksEachHasNoRareTwice() {
        var collections = collections(24);
        var players = IntStream.rangeClosed(1, 8)
                .mapToObj(number -> new PlayerId("Player " + number))
                .toList();
        for (var round = 0; round < 3; round++) {
            players.forEach(player -> collections.acquire(player, "8ed"));
        }

        var rares = new ArrayList<PrintData>();
        for (var player : players) {
            var boosters = collections.unopened(player);
            assertThat(boosters).hasSize(3);
            boosters.forEach(booster ->
                    rares.addAll(rares(collections.open(player, booster.id()).cards())));
        }

        assertThat(rares).hasSizeBetween(20, 24).doesNotHaveDuplicates();
        assertThat(collections.supply("8ed").orElseThrow().left()).isEqualTo(12);
    }

    @Test
    void twoProgramsThatAcquireAtOnceNeverGetTheSamePack() throws Exception {
        collections(25).acquire(ANNA, "8ed");
        var places = new ConcurrentLinkedQueue<BoxPlace>();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var programs = List.of(ANNA, BEN).stream()
                    .map(player -> executor.submit(() -> {
                        var collections = collections(player.name().length());
                        for (var pack = 0; pack < 40; pack++) {
                            places.add(
                                    collections.acquire(player, "8ed").place().orElseThrow());
                        }
                    }))
                    .toList();
            for (var program : programs) {
                program.get();
            }
        }

        // With the first booster, 81 packs: two boxes of 36, and 9 of a third.
        assertThat(places).hasSize(80).doesNotHaveDuplicates();
        assertThat(places.stream().map(BoxPlace::box).distinct()).hasSize(3);
        assertThat(collections(1).supply("8ed").orElseThrow().left()).isEqualTo(27);
    }

    @Test
    void aBoosterWhoseCardsTheProductNoLongerHasStaysUnopened() {
        var unknown = new PrintId(UUID.randomUUID(), Finish.NONFOIL);
        var booster = store().take(ANNA, "8ed", () -> List.of(List.of(unknown)));
        var collections = collections(26);

        assertThatThrownBy(() -> collections.open(ANNA, booster.id()))
                .isInstanceOf(CollectionException.class)
                .hasMessageContaining("holds the print " + unknown)
                .hasMessageContaining("stays unopened");

        assertThat(collections.unopened(ANNA)).containsExactly(booster);
        assertThat(collections.inventory(ANNA)).isEmpty();
        // Its cards are still sealed in it.
        assertThat(store().open(ANNA, booster.id(), (unopened, inside) -> inside))
                .isEqualTo(booster);
        assertThat(store().inventory(ANNA)).containsExactly(unknown);
    }

    @Test
    void theBoxKeepsItsPacksWhenTheProductChanges() {
        var print = new PrintId(UUID.randomUUID(), Finish.NONFOIL);
        var other = new PrintId(UUID.randomUUID(), Finish.NONFOIL);
        var store = store();

        var first = store.take(ANNA, "8ed", () -> List.of(List.of(print), List.of(other, print)));
        // The box is only cut when a new one starts: the second booster is the second pack of the first box.
        var second = store.take(BEN, "8ed", () -> {
            throw new IllegalStateException("no new box");
        });

        assertThat(second.place())
                .contains(new BoxPlace(first.place().orElseThrow().box(), 2));
        assertThat(store.supply("8ed").orElseThrow().left()).isZero();
        store.open(BEN, second.id(), (unopened, inside) -> {
            assertThat(inside).containsExactly(other, print);
            return inside;
        });
        assertThatThrownBy(() -> store.take(ANNA, "8ed", List::of)).isInstanceOf(IllegalArgumentException.class);
        assertThat(store.unopened(ANNA)).containsExactly(first);
    }

    @Test
    void aBoosterIsOpenedOnceAndOnlyByItsPlayer() {
        var collections = collections(3);
        var booster = collections.acquire(ANNA, "8ed");

        assertThatThrownBy(() -> collections.open(BEN, booster.id()))
                .isInstanceOf(CollectionException.class)
                .hasMessageContaining("Ben has no unopened booster with the number " + booster.id());
        collections.open(ANNA, booster.id());
        assertThatThrownBy(() -> collections.open(ANNA, booster.id())).isInstanceOf(CollectionException.class);

        assertThat(collections.inventory(ANNA)).hasSize(15);
        assertThat(collections.inventory(BEN)).isEmpty();
    }

    @Test
    void everyPlayerHasACollection() {
        var collections = collections(4);
        var annas = collections.acquire(ANNA, "8ed");
        var bens = collections.acquire(BEN, "8ed");

        collections.open(BEN, bens.id());

        assertThat(collections.unopened(ANNA)).containsExactly(annas);
        assertThat(collections.unopened(BEN)).isEmpty();
        assertThat(collections.inventory(ANNA)).isEmpty();
        assertThat(collections.inventory(BEN)).hasSize(15);
    }

    @Test
    void theCollectionIsKeptInItsFile() {
        var booster = collections(5).acquire(ANNA, "8ed");
        var opened =
                collections(5).open(ANNA, collections(5).acquire(ANNA, "8ed").id());

        var later = collections(6);

        assertThat(file).exists();
        assertThat(later.unopened(ANNA)).containsExactly(booster);
        assertThat(later.inventory(ANNA))
                .isEqualTo(HashMultiset.create(
                        opened.cards().stream().map(PrintData::id).toList()));
    }

    @Test
    void aFileOfAnotherVersionIsRefused() throws Exception {
        collections(1).acquire(ANNA, "8ed");
        var content = Files.readAllBytes(file);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var statement = connection.createStatement()) {
            statement.execute("PRAGMA user_version = 99");
        }

        assertThatThrownBy(() -> store().unopened(ANNA))
                .isInstanceOf(CollectionException.class)
                .hasMessageContaining("Update the code");
        assertThat(Files.readAllBytes(file)).hasSameSizeAs(content);
    }

    /** Writes a file as the version before the boxes did: a booster was a row, without cards. */
    private void writeFileWithoutBoxes() throws Exception {
        Files.createDirectories(file.getParent());
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE booster (id INTEGER PRIMARY KEY AUTOINCREMENT, player TEXT NOT NULL,"
                    + " product TEXT NOT NULL)");
            statement.execute("CREATE INDEX booster_player ON booster (player)");
            statement.execute("CREATE TABLE inventory (player TEXT NOT NULL, print_id TEXT NOT NULL,"
                    + " copies INTEGER NOT NULL CHECK (copies > 0), PRIMARY KEY (player, print_id)) WITHOUT ROWID");
            statement.execute("INSERT INTO booster (player, product) VALUES ('Anna', '8ed'), ('Ben', '8ed'),"
                    + " ('Anna', '8ed')");
            statement.execute("INSERT INTO inventory VALUES ('Anna', '" + OWNED + "', 2)");
            statement.execute("PRAGMA user_version = 1");
        }
    }

    @Test
    void aFileFromBeforeTheBoxesKeepsItsBoostersAndItsInventory() throws Exception {
        writeFileWithoutBoxes();
        var collections = collections(27);

        // The old boosters have no box. They open as before: their cards are decided when they are opened.
        assertThat(collections.unopened(ANNA))
                .containsExactly(new UnopenedBooster(1, "8ed"), new UnopenedBooster(3, "8ed"));
        assertThat(collections.unopened(BEN)).containsExactly(new UnopenedBooster(2, "8ed"));
        assertThat(collections.inventory(ANNA)).containsExactly(OWNED, OWNED);
        assertThat(collections.supply("8ed")).isEmpty();
        var opened = collections.open(ANNA, 3);
        assertThat(opened.booster().place()).isEmpty();
        assertThat(opened.cards()).hasSize(15);
        assertThat(collections.inventory(ANNA)).hasSize(17);
        assertThat(collections(28).open(BEN, 2).cards()).hasSize(15).isNotEqualTo(opened.cards());

        // New boosters come from a box, beside the old ones.
        var booster = collections.acquire(ANNA, "8ed");
        assertThat(booster.id()).isEqualTo(4);
        assertThat(booster.place().orElseThrow().pack()).isEqualTo(1);
        assertThat(collections.unopened(ANNA)).containsExactly(new UnopenedBooster(1, "8ed"), booster);
        assertThat(collections.open(ANNA, booster.id()).cards()).hasSize(15);
        assertThat(collections.open(ANNA, 1).cards()).hasSize(15);
        assertThat(collections.inventory(ANNA)).hasSize(47);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var statement = connection.createStatement();
                var version = statement.executeQuery("PRAGMA user_version")) {
            assertThat(version.getInt(1)).isEqualTo(2);
        }
    }

    @Test
    void aPlayerNeedsAName() {
        assertThatThrownBy(() -> new PlayerId(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
