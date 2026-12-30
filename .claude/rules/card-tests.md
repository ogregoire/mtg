---
paths:
  - "mtg-engine-testing/**"
  - "mtg-engine-tests/**"
---

# Card tests

- Setting up the situation is the only shortcut. From there, everything goes through the engine as in a real game.
- Name everything: cards, players and counters. Never use a type of the model, or a text or model that is not the card's.
- Script every decision. Only passing, not attacking, not blocking and activating no mana ability need no answer.
- Together, the tests of a card check everything that its text does, with its choices and conditions, and what it does not
  do. The rulings of Scryfall give scenarios; find the rule behind each of them, and cite it with `@Rule`.
- Cards that differ only in their values share a test, with a `table`. Each of them is still named.
- If a test fails, find out from the rules whether the test or the engine is wrong. Never change it to make it pass.
- The framework contains no rules logic. Only the main session changes it, when a card needs something.
- `/write-card-test` has the steps and an example.
