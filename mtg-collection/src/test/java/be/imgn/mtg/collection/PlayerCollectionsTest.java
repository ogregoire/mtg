package be.imgn.mtg.collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.gaia.core.collect.HashMultiset;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlayerCollectionsTest {
    private static final PlayerId ANNA = new PlayerId("Anna");
    private static final PlayerId BEN = new PlayerId("Ben");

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

    private PlayerCollections collections(long seed) {
        return new PlayerCollections(
                store(), new BoosterCatalog(Fixtures.printSource("8ed")), new BoosterOpener(), new Random(seed));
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
    void theCardsOfABoosterAreDecidedWhenItIsOpened() {
        var booster = collections(1).acquire(ANNA, "8ed");
        var sameBooster = new CollectionStore(file.resolveSibling("other.db"), temporary).add(ANNA, "8ed");

        var opened = collections(11).open(ANNA, booster.id());
        var openedWithOtherLuck = new PlayerCollections(
                        new CollectionStore(file.resolveSibling("other.db"), temporary),
                        new BoosterCatalog(Fixtures.printSource("8ed")),
                        new BoosterOpener(),
                        new Random(12))
                .open(ANNA, sameBooster.id());

        assertThat(sameBooster).isEqualTo(booster);
        assertThat(opened.cards()).isNotEqualTo(openedWithOtherLuck.cards());
    }

    @Test
    void theInventoryCountsTheCopiesOfAPrint() {
        var store = store();
        var print = new PrintId(UUID.randomUUID(), Finish.NONFOIL);
        var foil = new PrintId(print.scryfallId(), Finish.FOIL);

        for (var copy = 0; copy < 3; copy++) {
            var booster = store.add(ANNA, "8ed");
            store.open(ANNA, booster.id(), unopened -> List.of(print, print, foil));
        }

        var inventory = store.inventory(ANNA);
        assertThat(inventory.count(print)).isEqualTo(6);
        assertThat(inventory.count(foil)).isEqualTo(3);
        assertThat(inventory).hasSize(9);
        assertThat(inventory.elementSet()).containsExactly(print, foil);
    }

    @Test
    void aFailureWhileOpeningLeavesTheBoosterUnopened() {
        var store = store();
        var print = new PrintId(UUID.randomUUID(), Finish.NONFOIL);
        var booster = store.add(ANNA, "8ed");
        store.open(ANNA, store.add(ANNA, "8ed").id(), unopened -> List.of(print));

        assertThatThrownBy(() -> store.open(ANNA, booster.id(), unopened -> {
                    throw new IllegalStateException("no luck");
                }))
                .hasMessage("no luck");
        // The first card is stored before the second fails, and is taken back.
        assertThatThrownBy(() -> store.open(
                        ANNA, booster.id(), unopened -> List.of(print, PrintId.parse(print.toString()), failing())))
                .isInstanceOf(NullPointerException.class);

        assertThat(store.unopened(ANNA)).containsExactly(booster);
        assertThat(store.inventory(ANNA)).containsExactly(print);
    }

    @SuppressWarnings("NullAway")
    private static PrintId failing() {
        return null;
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
        store().add(ANNA, "8ed");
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

    @Test
    void aPlayerNeedsAName() {
        assertThatThrownBy(() -> new PlayerId(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
