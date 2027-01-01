---
name: work-on-set
description: Work on the cards of a set until all of them parse and work in the engine. Use to start or continue a set, as in /work-on-set 8ED.
argument-hint: <set code>
---

# Work on the set $ARGUMENTS

Only work on it if every earlier set in `docs/sets.md` is complete. `./mtg status` shows that.

1. List what is missing: `./mtg oracle -s $ARGUMENTS -f modern --unparsed --by-size` and
   `./mtg test --results -s $ARGUMENTS -f modern`. Create the missing fixtures with `./mtg db fixtures -s $ARGUMENTS`.
2. Group the cards that need no new element of the model, and those that share a phrase. Start with the shortest texts.
3. For each phrase, read the rules and work out in this session how the model changes, as in `change-model`. Apply
   the tests of `docs/review.md` to the shape, and propose every new element, field or name to the user before it is
   built, all the phrases of the group in one message.
4. Let `card-test-writer` write the tests, then `card-implementer` make them pass. Work in parallel only on independent
   phrases, each in its own worktree. A group of simple cards is one task.
5. Check with `git diff` that `card-implementer` did not change a card test. If it reports that a test is wrong,
   `rules-expert` decides, and `card-test-writer` corrects it.
6. Let `card-reviewer` review the result, and fix what it finds. Let `model-reviewer` review the models of the new
   cards against `docs/review.md`, and bring its proposals to the user, who decides.
7. Run `./mtg test -s $ARGUMENTS -f modern` and `./mtg build`. Commit and push.

Never skip or approximate a card. If one is blocked, tell the user the card, the rule and what is missing.

When every card parses and has tests that pass, run `./mtg repo check`, mark the set in `docs/sets.md`, commit, push, report
briefly, and stop.
