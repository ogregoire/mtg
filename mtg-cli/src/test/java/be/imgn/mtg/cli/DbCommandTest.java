package be.imgn.mtg.cli;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.db.SyncResult;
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
}
