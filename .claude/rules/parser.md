---
paths:
  - "mtg-parser/**"
---

# mtg-parser

- The only pre-processing is replacing the card's own name with `~`. No regular expression and no splitting of oracle text:
  the grammar reads the whole text with dot-parse, or fails.
- dot-parse tries the alternatives of `anyOf` in order and does not come back to one that succeeded. Put the longer or more
  specific alternative first.
- The grammar reads everything once. The alternatives of one choice begin with different words; what they share is read
  once, and then the grammar branches: `phrase("can't be blocked").then(anyOf(...))`, never three alternatives that
  begin with "can't be blocked". A named parser reads one thing, and a bigger one is a composition of smaller ones.
  `DistinctBeginningsTest` fails when two alternatives of a choice begin with the same word or with the same parser,
  and when something optional or repeated is followed by something that begins with the same word. Its lists `KNOWN`
  and `KNOWN_FOLLOWING` can only shrink: never add to them.
- The shapes that read once: a verb and then a choice among what can follow it; a subject once and then its predicate,
  as in `Paragraphs.BEGUN_BY_THIS`; a value that is a cost and an effect until the words after it choose, as
  `Clauses.Act` for "Sacrifice a creature"; and sentences as steps, where `Clauses.Step` adds a sentence or changes the
  one before it, so that "If" is read once in `Clauses.IF`. Never use a lookahead that reads words to reject them.
- A parser that reads words which the model drops reports them with `Wording.reporting`. `Wording.reading` binds the
  collector to a `ScopedValue` around the one parse of a face, so nothing is kept between two parses: it is not global
  state, and the text is not read a second time.
- A fixed sentence of one card's process may stay a whole-sentence literal, as long as it is read once: the owner
  accepted that on 2027-01-02. Do not split one only to make it shorter.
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
