# Design decisions

Decisions that a later change might otherwise undo, with their reason. The newest is last.

## 2026-12-30: one launcher, run from source, behind `mtg` and `mtg.cmd`

Both scripts only start `.mvn/launcher/Launcher.java`, so they are strictly equivalent on every system. It uses nothing
but the JDK and is compiled by `java` itself, so `./mtg build` works when the project does not compile.

## 2026-12-30: quick commands compile with Error Prone

`./mtg <command>` skips Checkstyle, which does not affect the classes, but neither Error Prone nor NullAway. The parent's
`-Pfast` skips them: the classes it compiles would then be up to date for the next `./mtg build`, which would never check
them.

## 2026-12-30: `@Rule` is in its own module, `mtg-annotations`

Every module cites rules, so the annotation cannot be in `mtg-rules`, which contains the download code.

## 2026-12-30: SQLite for the card database

Several processes can read it at the same time, which H2 in embedded mode does not allow, and it is a single file. A
sync fills a new file and then replaces the old one, so a failure never damages the data. The table `source` records the
bulk files that a database was made from, so that it is rebuilt when it does not match the downloaded ones.

## 2026-12-30: Card data and fixtures in modules of their own

`mtg-card-data` holds the plain record that `mtg-db` stores and `mtg-parser` reads, so that neither depends on the
other. `mtg-fixtures` holds the same record for tests. It is a module, because the tests of several modules need the
same cards. The names of the JSON members are those of the record, not of Scryfall.

## 2026-12-30: One model for all continuous effects

Static abilities and resolving spells and abilities generate the same kinds of continuous effects (rules 611.2 and
611.3), so the model has one hierarchy, `Continuous`, for both. The duration belongs to the effect that starts it.
In the same way, triggered abilities, replacement effects and questions about the past share `EventPattern`.

## 2026-12-30: Continuous effects are recalculated from scratch

`Layers` computes a new `Board` from the state instead of updating objects, so nothing has to be undone when an effect
ends. It finds dependencies (rule 613.8) by trying what each effect would change about the others, not from a list of
known cases.

## 2026-12-30: Handlers of the engine are methods that return typed lambdas

One class per family of the model lists its handlers, contributed with `@IntoMap` under the simple name of the element.
Each one cites its rules, and `HandlersTest` fails if an element has no handler.
