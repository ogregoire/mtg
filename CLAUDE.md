# mtg

A Magic: The Gathering game in Java 25. Every card is parsed from its English oracle text into a model, and the engine
plays every element of that model exactly as the Comprehensive Rules say. The scope is the cards that are legal in Modern,
not the banned ones, one set at a time. [`docs/requirements.md`](docs/requirements.md) is the reference for what the
project must do, [`docs/decisions.md`](docs/decisions.md) says why it is built this way,
[`docs/patterns.md`](docs/patterns.md) says how the model is shaped, [`docs/review.md`](docs/review.md) says how the
owner reads a model, and [`docs/sets.md`](docs/sets.md) lists the sets in order.

## Starting a session

Run `./mtg status` to see how far the sets are, and read "Order of work" in the requirements to see what comes next.
Then use the skill for the task.

## Commands

Use `./mtg`, never `./mvnw`.

| Command | When |
|---|---|
| `./mtg compile` | While working: only checks that the main and the test code compile, in seconds. `./mtg compile <module>` for that module and those it depends on |
| `./mtg build` | Before every commit: builds everything, with every check, and runs all tests |
| `./mtg build <module>` | While working: only that module and those it depends on |
| `./mtg db sync` | To update the card data. It reuses recent data. Never use `--force` unless the user asks |
| `./mtg db fixtures <card name>`, `-s <set>` | To create or refresh the card data that tests use; `-s` also writes the prints of the set |
| `./mtg db prints -s <set>` | To list the prints of a set: every version and finish of its cards, with number, rarity and name; `--booster` for those found in boosters |
| `./mtg db rulings <card>` | To read the rulings of a card, which give scenarios for its tests |
| `./mtg oracle <card>` | To read oracle text as the parser receives it; `-s <set>` or `-f <format>` for many cards, with filters |
| `./mtg parse <card>` | To see the model of a card, or the text that fails; the same options, `--unparsed`, and `--model` for the text and the model of each card |
| `./mtg test <card>` | To run the tests of a card in the engine; the same options, such as `-s <set>`. It lists the cards without a test |
| `./mtg status` | To see how many cards of each set parse and work |
| `./mtg booster acquire <booster>`, `open [<number>]`, `list` | To give a player the next booster of the shared box, such as `8ED`, to open it into the inventory, and to list the unopened ones; `--player <name>` for another player |
| `./mtg booster box <booster>` | To see the box that all players take the boosters of a product from, and how many are left |
| `./mtg inventory` | To list the cards that a player owns, with the copies of each print |
| `./mtg gui` | To open the window of a player: a button gets a booster, opening it shows its cards and puts them in the inventory; `--player <name>` for another player. It needs a screen, and the card database |
| `./mtg repo check` | Before declaring a set complete, and before committing a change to the structure of the model or the grammar. The syncs run it when they bring something new |
| `./mtg rules show <number>` | To read a rule, with everything under it: `704.5a`, `704.5`, `704` |
| `./mtg rules search "<text>"` | To find rules and glossary entries |
| `./mtg rules sync` | To download a newer version of the rules; at most one check a day |
| `./mtg rules check` | To list the cited rules that a new version changed |

While working, check that the code compiles with `./mtg compile`: it runs no test, no Error Prone and no style check,
so it proves nothing else. Before a commit, run `./mtg build`. After a failure, search the log in `.mtg/logs/` first.
Run the build again only after changing something, starting with the tests that failed.

## Modules

| Module | What it is for | May depend on |
|---|---|---|
| `mtg-annotations` | `@Rule`, which cites the rules | nothing |
| `mtg-rules` | Reads, downloads and compares the rules, and finds the citations | nothing |
| `mtg-oracle` | The model of a card: records, enums and sealed interfaces | `mtg-annotations` |
| `mtg-engine` | Plays the game. Start with `GameFactory`; everything that happens goes through `Performer` | `mtg-oracle`, `mtg-annotations` |
| `mtg-card-data` | The plain data of a card and of its prints, as stored and parsed | nothing |
| `mtg-fixtures` | The card data and the prints that tests use | `mtg-card-data` |
| `mtg-parser` | Turns card data into the model. Start with `CardParser` | `mtg-oracle`, `mtg-card-data`, `mtg-annotations` |
| `mtg-engine-testing` | The framework of the card tests. Start with `Scenario`, `TestGame` and `Answers` | `mtg-engine`, `mtg-parser`, `mtg-fixtures` |
| `mtg-engine-tests` | Plays real cards in the engine; it has only tests | `mtg-engine-testing` and what it uses |
| `mtg-db` | Downloads the data of Scryfall into a local database | `mtg-card-data` |
| `mtg-products` | The print sheets of the sets, and the boosters cut from them. Start with `BoosterCatalog` and `BoosterOpener` | `mtg-card-data` |
| `mtg-collection` | What a player owns: unopened boosters, and an inventory of prints. Start with `PlayerCollections` | `mtg-products`, `mtg-card-data` |
| `mtg-gui` | The window of a player, with JavaFX. Start with `CollectionScreen`, which decides everything without JavaFX; `Gui` shows it | `mtg-collection`, `mtg-products`, `mtg-card-data`, `mtg-db` |
| `mtg-cli` | The commands of `./mtg` | every module |
| `mtg-repo` | The checks of `./mtg repo check`, only built with the Maven profile `repo` | every module |

## Principles

- **The Comprehensive Rules are the absolute law**, above everything else in the repository. Read them in `docs/rules`,
  never rely on memory, and cite them down to the subrule: `@Rule("704.5a")` in code, "rule 704.5a" in prose. A test fails
  if a cited rule does not exist. If a card contradicts the rules, the card wins, for that situation only: rule 101.1.
- **Ground everything** in the rules and in the current code. Read both, in this session, before acting.
- **A rule that is not implemented fails explicitly.** Never approximate one because it is rare or inconvenient.
- **Every element of the model follows [`docs/patterns.md`](docs/patterns.md) and passes the tests of
  [`docs/review.md`](docs/review.md).** Read both before changing or reviewing the model, and add to them when a review
  settles a new shape. A new shape or a rename is proposed to the user first, as `docs/review.md` says.
- The model contains no `null`, and no text except the name in `Named`. Before changing it, look for something to
  reuse or generalise. Refactoring an element that proves too specific is mandatory.
- **The model says exactly what the card says.** A text that is only nearly understood must fail.
- Prefer an element to a boolean. Keep the booleans that stay positive, and give the usual value as a default, such
  as with a second constructor.
- No "unknown" nodes, special cases for single cards, skipped tests or approximations.
- Never assume two players, and never keep the state of a game in a singleton.
- Never weaken a quality gate to make the build pass.
- Never edit the fixtures or `docs/rules/**/rules.txt` by hand, and respect the limits of the sites that the project downloads from.
- Mandatory libraries: [inject](https://imgn.dev/inject) for dependency injection,
  [gaia](https://imgn.dev/gaia) for utilities, [toml](https://imgn.dev/toml) for the configuration,
  [json](https://imgn.dev/json) for JSON, dot-parse for oracle text, JUnit and AssertJ for tests.
- Constructor injection only. Inject services, not data; contribute commands with `@IntoMap`. Everything is in English.

## Agents

| Agent | When |
|---|---|
| `rules-expert` | Before working on a mechanic whose rules are hard to find or to interpret |
| `rules-updater` | When a new version of the rules arrives |
| `card-test-writer` | To write the tests of cards, before they are implemented |
| `card-implementer` | To implement a phrase or a mechanic until those tests pass |
| `card-reviewer` | To review the result before it is accepted |
| `model-reviewer` | To review the models of a set card by card, before the user does, and after a change to the model |

Subagents do not see the conversation: give them the context they need. The main session integrates and commits.

## Skills

| Skill | When |
|---|---|
| `work-on-set` | To start or continue a set |
| `write-card-test` | To test a card in the engine |
| `change-model` | A phrase cannot be expressed yet, or an element is too specific |
| `new-card-data` | `./mtg db sync` reported new or changed cards, or a new set |
| `new-rules` | A new version of the rules was downloaded, or `./mtg rules check` reports something |

## Commits

Work on `main`. Commit small, coherent changes that pass `./mtg build`, with Conventional Commits, and push them.

## When to ask the user

A blocked card, a question that the rules do not settle, a missing feature in a mandatory library, a deviation from the
requirements, or a completed set.
