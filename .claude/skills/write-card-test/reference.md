# Reference of the card tests

Read the Javadoc of these classes in `mtg-engine-testing` for the details.

## Names

`Forest`; `3 Forest` for three of them; `Forest#first` gives a card a label or refers to it, and `#first` alone also does;
`Adarkar Wastes: 2` is its second activated ability; `Bob` is a player. Copies that nothing tells apart need no label.

## Setting up: `Scenario`

- `player(ALICE, p -> ...)` for each player, in the order of `Player`, then `startAt(player, step)`.
- `hand`, `library` (from the top; without it, twenty Plains), `graveyard`, `exile`, `battlefield`, `tapped`.
- `attached("Holy Strength", "Grizzly Bears")`, `counters("Grizzly Bears", 1, "+1/+1")`, `life(5)`, `mana("{G}{G}")`.
- The step has already begun, so an ability that triggers at its beginning needs an earlier start.
- `coins("heads", "tails")` says how the coins of the game land, in the order of the flips, whoever flips them. Every
  one of them must be flipped, and one flip more fails. Without it the coins are random: never expect a side then.

## Playing: `TestGame`

- `cast`, `play` (a land), `activate` (a permanent, or a card in the graveyard), `pass`, `resolve` (the top of the stack), `resolveStack`, `concede`.
- `advanceTo(step)` or `advanceTo(player, step)` lets everybody pass until that step begins.
- `assertIllegal("reason", () -> game.cast(...))` checks that the rules forbid it, for that reason. The game returns
  to what it was before, also after `advanceTo` with an illegal attack or block some steps later.
- A player can only act with priority: after a spell of Alice, `game.pass()` gives it to Bob.

## Deciding: `Answers`

They are the last arguments of the call during which the player decides. An answer that nobody needs fails the test.

- Costs: `paying("2 Forest")`, `spending("{G}")`, `producing("green")`, `sacrificing`, `discarding`, `tapping`, `x(3)`.
- Spells: `targeting` for each use of the word "target", `modes(1)`, `dividing(to("Bob", 2), to("Hill Giant", 1))`.
- Effects: `accepting()`, `declining()`, `choosing`, `finding`, `naming`, `enchanting`, `keeping`, `ordering`.
- `choosing` also takes a player, `choosing(BOB)`, and a step or phase in the words of the card: `choosing("draw step")`,
  `"main phase"`, `"combat phase"`.
- Coins: `calling("heads")` before a flip that is won or lost; `ignoring("tails")` for the coins without a result, or
  `ignoring("heads, lost")` when two coins show the same side; `stopping()` and `continuing()` for "until you choose
  to stop".
- `guessing(true)` or `guessing(false)` for "guesses whether …".
- Combat: `attacking("Grizzly Bears")`, `attacking(BOB, ...)`, `blocking("Wall", "Grizzly Bears")`,
  `assigning("Craw Wurm", to("Grizzly Bears", 2), to("Bob", 4))`.
- An option without a name has a number, from 1: `ordering("2", "1")`. Of two triggers of the same source,
  `Deathgazer: 1` is the first one.
- `by(BOB, ...)` when several players decide the same kind of thing.
- `by(ALICE, BOB, ...)` for what Alice decides for Bob while she controls him (rule 724.5). `by(ALICE, ...)` is any
  decision that Alice makes, and no answer `by(BOB, ...)` is used while Bob is controlled. Bob still casts, activates
  and attacks: `game.cast(BOB, ...)`. `game.decider(BOB)` says who decides for him.

## Checking

- `assertThat(game.permanent("..."))` and `assertThat(game.onStack("..."))`: `hasPowerToughness`, `hasExactColors`,
  `hasExactTypes`, `has("flying")`, `doesNotHave`, `hasAbilities(1)`, `hasNoAbilities`, `isTapped`, `isUntapped`,
  `hasDamage`, `hasCounters`, `isControlledBy`, `isAttachedTo`, `isAttacking`, `isBlocking`, `isNotInCombat`.
- With the assertions of AssertJ: `game.life(BOB)`, `mana`, `hand`, `library`, `graveyard`, `exile`, `battlefield`,
  `stack()` (from the top), `events()`, `canSee`, `activePlayer()`, `winner()`.

## Similar cards

```java
@CardTest(table = """
        Grizzly Bears | 2 | 2
        Hill Giant    | 3 | 3
        """)
void hasPowerAndToughness(Scenario scenario, String card, int power, int toughness) {
```
