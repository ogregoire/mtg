---
name: change-model
description: Change the model of the cards together with the parser and the engine. Use when a phrase of oracle text cannot be expressed yet, or when an element of mtg-oracle proves too specific.
---

# Change the model

1. Read `docs/patterns.md` and `docs/review.md`. The change must follow every pattern and pass every test of the
   review; if one does not fit, ask the user before going on.
2. Read the rules of the mechanic with `./mtg rules search` and `./mtg rules show`.
3. See how other cards use the phrase: `./mtg oracle -f modern --text "<phrase>"`.
4. Check what exists, in this order, and note what you considered:
   1. **Reuse** an element, or a composition of elements, that already has this meaning.
   2. **Generalise** an element that is close: turn what varies into a component, such as an amount or a selection.
   3. **Add an alternative** to an existing sealed interface.
   4. **Create** something new only if none of these fits.
   Do not merge what the rules distinguish, such as destroying and sacrificing. Do not generalise with flags.
5. Propose the shape to the user before you build it, unless they gave it: see "How to propose a change" in
   `docs/review.md`. Show the printed model before and after, for this card and for the other wordings of Modern, with
   the rule quoted and your recommendation. Ask one question, and implement what was approved, not more. Never commit a
   rename that was not asked for.
6. If an existing element is too specific, refactor it first, in a commit of its own: migrate every use, delete the old
   element, and leave the card tests as they are. They must still pass.
7. Change the model, then the grammar in `mtg-parser`, then the handler in `mtg-engine`. Test the parser with the text of a
   fixture and with a wrong text, and the engine with a model.
8. Run `./mtg parse "<card name>" --model`. Read the model aloud, and find the part that says each word of the card.
9. Run `./mtg build`, and commit. The message says which elements were considered, and why the change was needed.
10. If the change settles a shape that other elements will meet again, add it to `docs/patterns.md`, and add the
    decision to `docs/decisions.md`. Add a card test for each case that the user asked about.
