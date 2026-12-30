package be.imgn.mtg.engine.testing;

import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.testkit.engine.EventConditions.displayName;
import static org.junit.platform.testkit.engine.EventConditions.event;
import static org.junit.platform.testkit.engine.EventConditions.finishedSuccessfully;
import static org.junit.platform.testkit.engine.EventConditions.finishedWithFailure;
import static org.junit.platform.testkit.engine.TestExecutionResultConditions.message;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.platform.testkit.engine.EngineTestKit;

class CardTestExtensionTest {
    @Test
    void runsATestForEachCardAndShowsTheGameOfAFailure() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(Examples.class))
                .execute()
                .testEvents()
                .assertThatEvents()
                .haveExactly(1, event(displayName("Grizzly Bears"), finishedSuccessfully()))
                .haveExactly(
                        1,
                        event(
                                displayName("Hill Giant"),
                                finishedWithFailure(message(
                                        text -> text.contains("Turn 3 of Alice") && text.contains("Hill Giant 3/3")))));
    }

    /** Tests that only the test above runs. The second one is wrong. */
    @Tag("example")
    static class Examples {
        @CardTest(table = """
                Grizzly Bears | 2 | 2
                Hill Giant    | 9 | 9
                """)
        void hasPowerAndToughness(Scenario scenario, String card, int power, int toughness) {
            var game =
                    scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

            assertThat(game.battlefield(ALICE)).containsExactly(card);
            assertThat(game.permanent(card)).hasPowerToughness(power, toughness);
        }
    }
}
