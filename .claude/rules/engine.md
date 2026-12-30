---
paths:
  - "mtg-engine/**"
---

# mtg-engine

- Everything that happens is an `Action` that goes through `Performer`, so that replacement effects and triggers see it.
  Nothing else changes the state in a way that players could notice.
- An object that changes zones becomes a new one with another `ObjectId` (rule 400.7). Use `Board.known` for the last known
  information, and `CardId` only for the physical card.
- `ObjectView` shows an object after the continuous effects, in the layers of rule 613. `GameObject` is only its state.
- Never assume two players. "Opponent" is a group, and players act in turn order (rule 101.4).
- State belongs to one game: `@GameScoped`, never a singleton. Randomness comes from `GameState.random`.
- Each element of the model has one handler, contributed with `@IntoMap` under its simple name, with a `@Rule`.
- A new `Effect` also belongs in the switches of `Timing`, and a new `Continuous` in the one of `RuleEffects`.
- What is not implemented throws `UnsupportedElementException`. Never approximate it.
- Ask players through `Asker`, which checks the answer. An illegal answer throws `IllegalActionException`, and the game
  returns to what it was (rule 734.1).
- Test an element here with models made by `Models` and played by `Scenario`. Test cards in `mtg-engine-tests`.
