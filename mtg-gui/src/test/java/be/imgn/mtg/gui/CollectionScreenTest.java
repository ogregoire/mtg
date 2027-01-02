package be.imgn.mtg.gui;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.PrintId;
import be.imgn.mtg.carddata.PrintSource;
import be.imgn.mtg.collection.CollectionStore;
import be.imgn.mtg.collection.PlayerCollections;
import be.imgn.mtg.collection.PlayerId;
import be.imgn.mtg.collection.UnopenedBooster;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.products.BoosterCatalog;
import be.imgn.mtg.products.BoosterOpener;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The screen of a player, with the prints of the fixtures, a collection of its own and a known chance. */
class CollectionScreenTest {
    private static final PlayerId ANNA = new PlayerId("Anna");
    private static final PlayerId BEN = new PlayerId("Ben");
    private static final PrintSource PRINTS = Fixtures.printSource("8ed");

    /** A card database that was never downloaded. */
    private static final PrintSource NO_DATABASE = new PrintSource() {
        @Override
        public List<PrintData> prints(String set) {
            throw new UncheckedIOException(new NoSuchFileException("cards.db"));
        }

        @Override
        public Optional<PrintData> print(PrintId id) {
            throw new UncheckedIOException(new NoSuchFileException("cards.db"));
        }
    };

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

    private CollectionScreen screen(PlayerId player, PrintSource prints) {
        var catalog = new BoosterCatalog(prints);
        return new CollectionScreen(
                new PlayerCollections(store(), catalog, new BoosterOpener(), new Random(8)), catalog, prints, player);
    }

    @Test
    void showsNothingBeforeItReads() {
        var screen = screen(ANNA, PRINTS);

        assertThat(screen.player()).isEqualTo(ANNA);
        assertThat(screen.state()).isEqualTo(ScreenState.EMPTY);
    }

    @Test
    void aNewPlayerHasNothingButCanGetABooster() {
        var state = screen(ANNA, PRINTS).refresh();

        assertThat(state.products()).containsExactly(new Product("8ed", "Eighth Edition booster"));
        assertThat(state.unopened()).isEmpty();
        assertThat(state.opened()).isEmpty();
        assertThat(state.inventory()).isEmpty();
        assertThat(state.total()).isEqualTo("0 cards, 0 different prints");
        assertThat(state.problem()).isEmpty();
        assertThat(file).doesNotExist();
    }

    @Test
    void aBoosterThatThePlayerGetsStaysUnopened() {
        var screen = screen(ANNA, PRINTS);

        screen.acquire("8ed");
        var state = screen.acquire("8ed");

        assertThat(state.unopened()).extracting(UnopenedBooster::id).containsExactly(1L, 2L);
        assertThat(state.unopened()).allMatch(booster -> booster.product().equals("8ed"));
        assertThat(state.opened()).isEmpty();
        assertThat(state.inventory()).isEmpty();
        assertThat(state.problem()).isEmpty();
        assertThat(screen.state()).isEqualTo(state);
    }

    @Test
    void openingABoosterShowsItsCardsAndPutsThemInTheInventory() {
        var screen = screen(ANNA, PRINTS);
        screen.acquire("8ed");
        screen.acquire("8ed");

        var state = screen.open(1);

        var opened = state.opened().orElseThrow();
        assertThat(opened.booster().id()).isEqualTo(1);
        assertThat(opened.booster().product()).isEqualTo("8ed");
        assertThat(opened.cards()).hasSize(15);
        assertThat(state.unopened()).extracting(UnopenedBooster::id).containsExactly(2L);
        assertThat(state.inventory())
                .hasSize(15)
                .allMatch(line -> line.copies() == 1)
                .isSortedAccordingTo((one, other) -> PrintData.ORDER.compare(one.print(), other.print()));
        assertThat(state.inventory().stream().map(InventoryLine::print))
                .containsExactlyInAnyOrderElementsOf(opened.cards());
        assertThat(state.cards()).isEqualTo(15);
        assertThat(state.total()).isEqualTo("15 cards, 15 different prints");
        assertThat(state.problem()).isEmpty();
    }

    @Test
    void theCollectionIsStoredAndTheLastOpenedBoosterIsOnlyShown() {
        var screen = screen(ANNA, PRINTS);
        screen.acquire("8ed");
        var opened = screen.open(1);

        var later = screen.acquire("8ed");
        var otherWindow = screen(ANNA, PRINTS).refresh();
        var otherPlayer = screen(BEN, PRINTS).refresh();

        assertThat(later.opened()).isEqualTo(opened.opened());
        assertThat(otherWindow.opened()).isEmpty();
        assertThat(otherWindow.inventory()).isEqualTo(opened.inventory());
        assertThat(otherWindow.unopened()).extracting(UnopenedBooster::id).containsExactly(2L);
        assertThat(otherPlayer.unopened()).isEmpty();
        assertThat(otherPlayer.inventory()).isEmpty();
    }

    @Test
    void theInventoryCountsTheCopiesOfEveryPrintAndKeepsFoilsApart() {
        var screen = screen(ANNA, PRINTS);
        var boosters = 60;
        for (var booster = 1; booster <= boosters; booster++) {
            screen.acquire("8ed");
            screen.open(booster);
        }

        var state = screen.state();

        assertThat(state.unopened()).isEmpty();
        assertThat(state.cards()).isEqualTo(15 * boosters);
        assertThat(state.inventory().stream().mapToInt(InventoryLine::copies).sum())
                .isEqualTo(15 * boosters);
        assertThat(state.inventory())
                .isSortedAccordingTo((one, other) -> PrintData.ORDER.compare(one.print(), other.print()))
                .anyMatch(line -> line.copies() > 1)
                .anyMatch(line -> line.print().finish() == Finish.FOIL)
                .anyMatch(line -> line.print().finish() == Finish.NONFOIL);
        assertThat(state.inventory().stream().map(line -> line.print().id())).doesNotHaveDuplicates();
        assertThat(state.total())
                .isEqualTo("%d cards, %d different prints"
                        .formatted(15 * boosters, state.inventory().size()));
    }

    @Test
    void saysWhatThePlayerCannotDoAndForgetsItAfterTheNextAction() {
        var screen = screen(ANNA, PRINTS);
        screen.acquire("8ed");

        var noSuchBooster = screen.open(7);
        assertThat(noSuchBooster.problem())
                .hasValueSatisfying(
                        problem -> assertThat(problem).contains("Anna has no unopened booster with the number 7"));
        assertThat(noSuchBooster.unopened()).hasSize(1);
        assertThat(noSuchBooster.opened()).isEmpty();

        var noSuchProduct = screen.acquire("zzz");
        assertThat(noSuchProduct.problem())
                .hasValueSatisfying(problem -> assertThat(problem).contains("There is no booster \"zzz\""));
        assertThat(noSuchProduct.unopened()).hasSize(1);

        assertThat(screen.refresh().problem()).isEmpty();
    }

    @Test
    void withoutACardDatabaseItSaysToDownloadIt() {
        screen(ANNA, PRINTS).acquire("8ed");
        var screen = screen(ANNA, NO_DATABASE);

        var state = screen.refresh();

        assertThat(state.problem())
                .contains("There is no card database yet. Run ./mtg db sync first, then start this window again.");
        assertThat(state.products()).isEmpty();
        assertThat(state.unopened()).extracting(UnopenedBooster::id).containsExactly(1L);

        var opened = screen.open(1);
        assertThat(opened.problem())
                .hasValueSatisfying(problem -> assertThat(problem).contains("./mtg db sync"));
        assertThat(opened.opened()).isEmpty();
        assertThat(opened.unopened()).extracting(UnopenedBooster::id).containsExactly(1L);
        assertThat(opened.inventory()).isEmpty();
    }

    @Test
    void aCollectionThatCannotBeReadIsAProblemInPlainWords() throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "This is not a collection.");

        var state = screen(ANNA, PRINTS).acquire("8ed");

        assertThat(state.problem())
                .hasValueSatisfying(problem -> assertThat(problem)
                        .isNotBlank()
                        .doesNotContain("Exception")
                        .doesNotContain("\tat "));
        assertThat(state.unopened()).isEmpty();
    }

    @Test
    void aPrintThatTheCardDatabaseNoLongerHasIsCountedAndNotShown() {
        var before = screen(ANNA, PRINTS);
        before.acquire("8ed");
        var lost = before.open(1).opened().orElseThrow().cards().getFirst();
        var withoutIt = new PrintSource() {
            @Override
            public List<PrintData> prints(String set) {
                return PRINTS.prints(set);
            }

            @Override
            public Optional<PrintData> print(PrintId id) {
                return PRINTS.print(id).filter(print -> !print.equals(lost));
            }
        };

        var state = screen(ANNA, withoutIt).refresh();

        assertThat(state.inventory()).hasSize(14).noneMatch(line -> line.print().equals(lost));
        assertThat(state.cards()).isEqualTo(15);
        assertThat(state.total()).isEqualTo("15 cards, 14 different prints");
        assertThat(state.problem())
                .hasValueSatisfying(problem -> assertThat(problem).contains("1 of the prints", "./mtg db sync"));
    }
}
