---
name: new-card-data
description: Handle new or changed card data. Use after ./mtg db sync reported new, removed or changed cards, or when a newly released set must be added to docs/sets.md.
---

# New card data

1. Read the output of the sync: it lists the new, removed and changed cards, with the old and new values. Do not sync
   again to see it, because the second run has nothing to report.
2. Refresh the fixture of every changed card that has one: `./mtg db fixtures "<card name>"`. The fixtures are in
   `mtg-fixtures/src/main/resources/be/imgn/mtg/fixtures`. Never edit them by hand.
3. Run `git diff` on the fixtures. For each change, decide whether the meaning of the card changed:
   - **Only the wording**: the model of the card must stay the same.
   - **The meaning too**: read the rules involved, update the tests of the card first, and then the implementation.
4. Run `./mtg build`. A card of a completed set that no longer works comes before any other work.
5. If a set was released since the last one in `docs/sets.md`, add it there, in the order of the release dates. That file
   says which sets are included. A set that is not released yet is not added.
6. Commit with a message that names the cards and what changed, and push.
