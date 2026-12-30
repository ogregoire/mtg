---
name: change-model
description: Change the model of the cards together with the parser and the engine. Use when a phrase of oracle text cannot be expressed yet, or when an element of mtg-oracle proves too specific.
---

# Change the model

1. Read the rules of the mechanic with `./mtg rules search` and `./mtg rules show`.
2. See how other cards use the phrase: `./mtg oracle -f modern --text "<phrase>"`.
3. Check what exists, in this order, and note what you considered:
   1. **Reuse** an element, or a composition of elements, that already has this meaning.
   2. **Generalise** an element that is close: turn what varies into a component, such as an amount or a selection.
   3. **Add an alternative** to an existing sealed interface.
   4. **Create** something new only if none of these fits.
   Do not merge what the rules distinguish, such as destroying and sacrificing. Do not generalise with flags.
4. If an existing element is too specific, refactor it first, in a commit of its own: migrate every use, delete the old
   element, and leave the card tests as they are. They must still pass.
5. Change the model, then the grammar in `mtg-parser`, then the handler in `mtg-engine`. Test the parser with the text of a
   fixture and with a wrong text, and the engine with a model.
6. Run `./mtg parse "<card name>"` and read the model word by word against the text of the card.
7. Run `./mtg build`, and commit. The message says which elements were considered, and why the change was needed.
