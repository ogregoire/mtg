---
paths:
  - "mtg-parser/**"
---

# mtg-parser

- The only pre-processing is replacing the card's own name with `~`. No regular expression and no splitting of oracle text:
  the grammar reads the whole text with dot-parse, or fails.
- dot-parse tries the alternatives of `anyOf` in order and does not come back to one that succeeded. Put the longer or more
  specific alternative first.
- Match words with `phrase(...)`, and with `opening(...)` where a sentence can begin. The helpers are in `Words`.
- A phrase that refers to targets, "it" or "that player" returns a `Phrase`, which its `Scope` resolves. A pronoun with
  more than one possible meaning must fail.
- Write a grammar rule for a phrase, not for a card. Look at its other uses first:
  `./mtg oracle -f modern --text "<phrase>"`.
- A text that is only nearly understood must fail. `ExactnessTest` removes every word of every fixture: do not add an
  exception there unless the word only repeats what the sentence already says.
- Reminder text, ability words and flavor words are recognised, left out of the model and listed separately.
- Each rule of the grammar cites the Comprehensive Rules with `@Rule`.
- Tests use the text of the fixtures, and also check that a wrong text fails.
