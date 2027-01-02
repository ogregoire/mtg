package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.db.SyncResult;
import be.imgn.mtg.fixtures.Fixtures;
import org.junit.jupiter.api.Test;

class DbCommandTest {
    @Test
    void saysWhetherTheFirstCardsCreateOrPopulateTheDatabase() {
        assertThat(DbCommand.describe(new SyncResult.Filled(true, true, 3)))
                .isEqualTo("Created the card database with 3 cards.");
        assertThat(DbCommand.describe(new SyncResult.Filled(true, false, 3)))
                .isEqualTo("Populated the empty card database with 3 cards.");
        assertThat(DbCommand.describe(new SyncResult.Filled(false, true, 3)))
                .isEqualTo("Created the card database with 3 cards from the files that were already downloaded.");
    }

    @Test
    void showsAPrintOnOneLine() {
        var forest = Fixtures.prints("8ed").stream()
                .filter(print -> print.collectorNumber().equals("347★"))
                .findFirst()
                .orElseThrow();

        assertThat(PrintTable.line(forest)).isEqualTo("8ed  347★    common    foil     Forest");
        assertThat(PrintTable.HEADER).isEqualTo("Set  Number  Rarity    Finish   Name");
    }
}
