---
paths:
  - "mtg-oracle/**"
---

# mtg-oracle

- The model says what a card means, not how it is worded: two wordings with the same meaning give the same model.
- Use sealed interfaces for alternatives and records for combinations. Everything is immutable and small. Make an invalid
  combination impossible to write.
- No `null`, not even in a collection: records reject it. Express absence with an alternative or an empty collection.
- No `String` or any other text, except the name in `Named`. `ModelTypesTest` checks every component.
- Take lists of values, such as subtypes and keywords, from the rules, and cite the rule.
- Interfaces and enums have no fields besides their constants: use a `switch (this)` in a method instead.
- Keep booleans positive, and give the usual value as a default with a second constructor.
- No dependency injection: this module only contains data.
- Before any change, follow the skill `change-model`: reuse first, then generalise, and add something only as a last resort.
- After adding an element, the engine needs a handler for it: `HandlersTest` fails until it has one with a `@Rule`.
