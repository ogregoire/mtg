---
name: write-card-test
description: Write the tests that prove that a card works in the engine. Use for a card without a test in ./mtg test, before implementing a new card, and when the text of a card changed.
---

# Write the tests of a card

1. Read the card with `./mtg oracle "<card name>"`. If its fixture is missing, create it with `./mtg db fixtures`.
2. Read the rules involved with `./mtg rules show` and `./mtg rules search`. Read the rulings of the card with
   `./mtg db rulings "<card name>"`, and find the rule behind each one.
3. List what the text does: every ability, choice, condition and duration, and what it must not affect. Add what a
   reader would ask next, "what happens if …": the same effect before and after another one in the turn, an ability
   that was granted and is not in the text, an object that changed zones, two players who are both concerned.
4. Write one scenario for each item of that list. Expect what the rules say, never what the engine happens to do.
5. Run `./mtg test "<card name>"`. If a test fails, the message shows the game and its history. Check the rules, then report
   a bug of the engine instead of changing a correct test.

The tests are in `mtg-engine-tests/src/test/java/be/imgn/mtg/engine/tests`, in a class for each group of similar cards.

## Example

```java
@CardTest("Giant Growth")
@Rule("514.2")
void lastsUntilEndOfTurn(Scenario scenario) {
    var game = scenario.player(ALICE, p -> p.hand("Giant Growth").battlefield("Forest", "Grizzly Bears"))
            .player(BOB)
            .startAt(ALICE, PRECOMBAT_MAIN);

    game.cast(ALICE, "Giant Growth", paying("Forest"), targeting("Grizzly Bears"));
    game.resolve();
    assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);

    game.advanceTo(BOB, UPKEEP);
    assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
}
```

[reference.md](reference.md) lists what a scenario, a game, an answer and an assertion can do.
