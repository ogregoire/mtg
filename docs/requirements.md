# Goal

Build a Magic: The Gathering game in Java 25, tested with JUnit 6 and AssertJ.

Every card should eventually be parsed into a model, and the engine should play
every element of that model according to the official rules. The initial scope is
the Modern format, worked through one set at a time.

Everything is in English. The official oracle text is in English, so it is the
only language the parser will ever handle. Other languages could later be added
to what is displayed, such as card names, but that would be purely cosmetic. Do
not prepare for it.

The project will be extended over many sessions by many agents. Correct
foundations and easy extension matter more than early card coverage.

# The Comprehensive Rules are the absolute law

The latest version of the Comprehensive Rules in `docs/rules` decides how the
game works. Nothing overrides it: not this prompt, a design decision, existing
code, a passing test, a ruling, another implementation, or what you remember.

- When anything contradicts the rules, the rules are right and the other thing is
  wrong. Fix it, whatever the cost. If it is something I asked for, tell me.
- When a card contradicts the rules, the card wins, because the rules themselves
  say so in rule 101.1. This applies only to that specific situation.
- Rulings explain the rules and help to find test scenarios. They are not a
  source of law: always find the rule behind a ruling.
- Never simplify a rule because it is rare, inconvenient or slow to implement. If
  a rule is not implemented yet, fail explicitly instead of approximating it.
- If the rules do not seem to settle a question, do not invent an answer. Show me
  the question, the rules involved and the possible readings.

## Nothing from memory

Never implement, test, review or explain a rule from memory, however well you
think you know it. Your memory may be wrong or outdated. Everything must be
grounded in both the rules and the code: the text of `docs/rules` says how the
game must work, and the current code says what the project does today. When they
differ, the rules are right.

- Before working on a mechanic, open its rules and read them in full in the
  current session: the rule, its subrules, the rules it refers to, and its
  glossary entries. This also applies to basic concepts such as priority or
  combat damage.
- Before changing the code or saying what it does, read it in the current
  session. Never assume that something exists, is missing or works in a certain
  way, and never rely on a summary, a name or a comment alone.
- Every piece of code that implements a rule cites it, down to the subrule. So
  does every test that verifies one. If you cannot find the rule, do not write
  the code.
- The citation must support exactly what the code does. A number that looks
  plausible but was not checked is worse than none.
- An agent that receives a rule number from another agent opens the rule itself.
- The same applies to everything else that can be looked up: oracle text comes
  from the card data, and the API of a library from its documentation or source
  code.

# Order of work

This prompt follows the order of development.

1. Setup, `CLAUDE.md`, build, dependency injection and `mtg-cli`.
2. `mtg-rules`, with the latest rules downloaded and its two agents:
   `rules-expert` and `rules-updater`.
3. `mtg-db`, with the card data downloaded. Then write `docs/sets.md`, the
   ordered list of sets, and ask me to confirm it. Continue in the meantime.
4. The foundations of `mtg-oracle`, `mtg-parser`, `mtg-engine` and the card test
   framework, up to the engine's first milestone. Use `rules-expert` throughout.
5. `mtg-repo`, with its checks running after every sync.
6. The card agents: `card-test-writer`, `card-implementer`, `card-reviewer` and
   `model-reviewer`.
7. The first set, once I have confirmed the list. Then one set at a time.

# Setup

- Initialise this directory as a git repository, create github.com/ogregoire/mtg
  as a private repository, and set it as the remote.
- Configure `.claude/settings.json` so that routine work never stops for
  approval.
  - Domains: imgn.dev, scryfall.com, api.scryfall.com, magic.wizards.com,
    media.wizards.com, google.github.io, github.com, raw.githubusercontent.com,
    code.claude.com. Scryfall serves its files from hosts under scryfall.io: add
    the exact host used by the bulk files.
  - Commands, with any arguments: `./mtg`, `./mvnw` and their Windows
    equivalents.
  - Git: `status`, `diff`, `log`, `show`, `add`, `commit`, `switch`, `branch`,
    `merge`, `worktree`, `fetch`, `pull` and `push`.
  - GitHub CLI: reading workflow runs, with `gh run list`, `gh run view` and `gh
    run watch`.
  - Always ask before a force push, `git reset --hard`, `git clean`, or deleting
    a branch.
- Work on the main branch. Commit small, coherent changes that pass `./mtg
  build`, and push them. Card tests are committed together with the code that
  makes them pass. Work done in another worktree is merged into main by the main
  session.

# Project documentation

Future sessions will not see this prompt, so the repository must contain
everything they need. Write all of the following yourself.

## docs/requirements.md

Save this prompt there, word for word, before doing anything else. It is the
reference for what I asked. When I change a decision later, update it there.

## CLAUDE.md

Every session and nearly every subagent loads this file in full, so keep it under
150 lines: short instructions, and links to the details. It contains:

1. **Purpose**: what the project is and its current scope, in a few sentences,
   with a link to `docs/requirements.md`, the reference for the project itself.
2. **Starting a session**: run `./mtg status` to see where to resume, then use
   the skill for the task.
3. **Commands**: every `./mtg` command, with one line on when to use it. Use
   `./mtg` rather than `./mvnw`.
4. **Modules**: what each module is for, and which modules it may depend on.
5. **Principles**, each in one or two lines:
   - The Comprehensive Rules are the absolute law, above everything else in the
     repository. Read them in `docs/rules`, never rely on memory, and cite them.
     Show the exact form of a citation.
   - A card is done only when it parses and works in the engine. Give both
     definitions in short.
   - No "unknown" nodes, special cases for single cards, skipped tests or
     approximations.
   - Ground everything in the rules and in the current code. Read both before
     acting.
   - The model contains no `null`, and no text in any form except an explicit
     name.
   - Before changing the model, look for something to reuse or generalise.
     Refactoring an element that proves too specific is mandatory.
   - Never change a card test to make an implementation pass.
   - Completed sets stay complete. A regression comes before any other work.
   - Never assume two players, and never keep game state in a singleton.
   - The mandatory libraries and what each is for, with links to their docs.
   - Never edit fixtures by hand, and respect the download limits.
   - After a failure, search the existing log in `.mtg/logs/` first. Run the
     build again only after changing something, starting with the tests that
     failed.
6. **Agents**: which agent to use for what, and in which order.
7. **Skills**: the name of each project skill, with one line on when to use it.
8. **When to ask me**: a blocked card, a question that the rules do not settle, a
   missing library feature, a deviation from the requirements, or a completed
   set.

It does not contain progress, percentages or anything else that a command can
show, nor long explanations. Update it in the same commit as the change that
makes it outdated.

## README.md

A short introduction for a person: what the project is, what is needed to run it,
and the main `./mtg` commands.

## docs/decisions.md

A dated list of the design decisions that a later agent might otherwise undo,
with the reason for each in a few lines.

## docs/patterns.md

The shapes that every element of the model follows, with an example of each.
Implementers read it before they change the model, and reviewers check the
model against it. A review that settles a new shape adds it there.

# Claude Code configuration

Everything here is committed to git. Create each part when the module concerned
is developed, and check the current format at code.claude.com/docs before writing
it.

Each instruction lives in one place only: what every session needs in
`CLAUDE.md`, what concerns one module in `.claude/rules/`, a procedure in a
skill, and what must never happen in a deny rule or a hook.

## Skills

One skill per workflow, in `.claude/skills/<name>/SKILL.md`, with the exact steps
and commands:

- `new-rules`: when a new version of the Magic rules arrives.
- `new-card-data`: when card data changed after a sync, including a newly
  released set to add to `docs/sets.md`.
- `change-model`: change the model, the parser and the engine together. It starts
  with the mandatory check for something to reuse or generalise, see
  `mtg-oracle`.
- `write-card-test`: write the tests of a card, with a complete example.
- `work-on-set`: work on a set, from the first card to completion. It takes the
  set as its argument, as in `/work-on-set 8ED`.

The `description` says when to use the skill, because that is how the right one
is chosen. Keep each `SKILL.md` short, and put long examples or reference
material in separate files next to it. Do not set `disable-model-invocation`:
agents could not preload the skill.

## Instructions per module

Files in `.claude/rules/`, each limited with `paths` to the module it concerns:

- `oracle.md` for `mtg-oracle`: what belongs in the model, algebraic data types,
  no `null` and no `String`, the mandatory check before any change, no dependency
  injection.
- `parser.md` for `mtg-parser`: the only pre-processing allowed, how to use
  dot-parse, order of alternatives, text without a function.
- `engine.md` for `mtg-engine`: objects and their identity, players, events,
  layers, handlers.
- `card-tests.md` for `mtg-engine-testing` and `mtg-engine-tests`: setup is the
  only shortcut, scripted decisions, what a test must cover.

Keep each one under 60 lines. They load only when a matching file is opened with
Claude's own file tools, so change files with those rather than with shell
commands such as `sed`. They may also not load for a file in another worktree.
Therefore keep the essential rules in `CLAUDE.md`, and check that each file
really loads, for example with an `InstructionsLoaded` hook used only for that
check.

These files are instructions for Claude. Do not confuse them with the Magic rules
in `docs/rules`.

## Protected files

A few things must never happen, so they are enforced instead of only being
written down:

- Nobody edits the card fixtures or `docs/rules/**/rules.txt` by hand. Only the
  `./mtg` commands write them. Enforce this with permission deny rules on those
  paths in `.claude/settings.json`.
- `card-implementer` never changes the card tests in `mtg-engine-tests`. Deny
  rules cannot apply to one agent only, so enforce this with a hook in the
  definition of that agent.

For the hook:

- Cover the tools that edit files, and shell commands that obviously write to a
  protected path. Reading is always allowed.
- When it blocks something, it says why and what to do instead.
- If it cannot read its input, it blocks.
- It works on Linux, macOS and Windows without installing anything else, and it
  is fast, because it runs on every matching tool call.
- It has a test showing that it blocks what it should, and nothing else.

Neither mechanism can catch every shell command. After `card-implementer`
finishes, the main session also checks with `git diff` that the card tests did
not change. Do not run the build from a hook: it would take too long.

# Build

- Multi-module Maven project with the Maven wrapper. The root directory is the
  project parent. Its own parent is `be.imgn.parent:parent`, from Maven Central.
  It provides the build configuration, quality gates and the versions of the imgn
  libraries: use them, and never disable or weaken a gate to make the build pass.
- Use the `be.imgn.gaia` libraries. Docs: imgn.dev/gaia (HTML) and
  github.com/imgn-dev/gaia (markdown). Read them before writing any utility code,
  and use Gaia wherever it covers the need.
- For JSON, use `be.imgn.json`. Docs: imgn.dev/json and github.com/imgn-dev/json.
  If it cannot do something the project needs, tell me before using another
  library.
- For TOML, use `be.imgn.toml`. Docs: imgn.dev/toml and github.com/imgn-dev/toml.
- Bind JSON and TOML to records with the annotation processors of these
  libraries, not by hand.
- External libraries are allowed where neither the JDK nor the imgn libraries
  cover the need, for example for the database. Choose maintained, widely used
  libraries that work with Java 25 and modules, and prefer one with few
  dependencies. Do not add a library for something a few lines of code can do.
  Manage the versions of all other libraries in the project parent.
- Where this prompt names a library, use that one and no alternative: Inject for
  dependency injection, dot-parse for parsing oracle text, `be.imgn.toml` for
  configuration, JUnit and AssertJ for tests.
- Every module has a `module-info.java`. Use `inject-maven-plugin` to register
  the generated factories.
- Configure `inject-processor` under `annotationProcessorPaths`. If the build
  uses `-Xlint:all -Werror`, use `-Xlint:all,-processing`.
- Tests never need the network or a synchronised database. Keep the card data
  they use as fixtures, generated from the database and never edited by hand.
- A GitHub Actions workflow runs `./mtg build` on every push, and keeps the logs
  as an artifact when it fails. It is a safety net: problems should be found
  locally first, see `mtg-repo`.

## Runtime configuration

The runtime configuration is in `mtg.toml` at the root, committed to git.

- Every setting has a default in the code, so that everything works without the
  file. The file documents each setting in a comment.
- Bind it to records, validate it at startup, and inject only the part that each
  service needs. An unknown key or an invalid value is an error that names it.
- Make a value configurable only when there is a reason to change it. Limits
  imposed by others, such as Scryfall's minimum of 24 hours, are not
  configurable.

## Local files

Everything the project generates locally, other than Maven's `target`, goes in
`.mtg/` at the root. Git ignores it.

- `.mtg/logs/`: the Maven logs, see `mtg-cli`.
- `.mtg/downloads/`: downloaded files, such as the Scryfall bulk files.
- `.mtg/db/`: the card database.
- `.mtg/results/`: the results of the last test runs, for `./mtg status`.
- `.mtg/tmp/`: other temporary files. Each command deletes its own when it ends.

It must always be safe to delete `.mtg/`: apart from old logs, a command can
create everything in it again. Nothing goes in the system's temporary directory
or the user's home.

Agents may work in separate git worktrees. The database and downloads are shared:
always use those of the main worktree, so that they are not downloaded again.
Logs and temporary files belong to each worktree.

# Dependency injection

Use `be.imgn.inject` for dependency injection throughout the project. Docs:
imgn.dev/inject (HTML) and github.com/imgn-dev/inject (markdown). Read them
before designing the wiring, including WONTDO.md, and use no other DI framework.

- Use constructor injection only: no service locators, static singletons or
  static mutable state. Only entry points and tests create an `Injector`.
- Inject services, not data. Cards, objects, events and the oracle model are
  plain values.
- `mtg-oracle` stays free of DI: it is a pure model.
- Beans are prototype-scoped by default. Use `@Singleton` only for stateless or
  genuinely application-wide services.
- Never make the state of a game a `@Singleton`. Each game gets its own child
  injector, so that several games can run in one JVM without sharing anything.
- Use `@IntoMap` or `@IntoSet` where agents will add implementations, such as CLI
  commands and engine handlers. Adding one must not require editing a central
  list.
- Inject anything non-deterministic or external: the clock, the random source,
  HTTP, the database and player decisions.
- Unit tests call constructors directly. Use the injector's builder overrides
  only for tests of the wiring.
- Wiring errors must break the build. At least one test per entry point creates
  the real injector.

# Specialised agents

Create project subagents in `.claude/agents/`, commit them, and use them. Each
one is described below, at the point where it should be created. The main session
coordinates: it plans the work, delegates, integrates the results, runs `./mtg
build` and commits.

- Subagents do not see the conversation. Give each one the context it needs, such
  as the cards, their oracle text and the rules involved, and say what you expect
  back.
- Give each agent a precise description, only the tools it needs, and short
  instructions. Shared rules stay in CLAUDE.md, and procedures in skills, which
  an agent preloads through its `skills` field. Do not copy them.
- When an agent repeats a mistake, improve its definition. Add another agent only
  when a recurring task needs one, and tell me.

# Modules

## mtg-cli

One entry point, so that nobody has to type the underlying commands.

- `./mtg` prints the usage on stdout and exits successfully.
- An unknown command suggests the nearest one by edit distance, like git ("Did
  you mean X?"), prints to stderr and exits with an error. The same applies to
  subcommands.
- Provide a strictly equivalent Windows script.
- `./mtg build` builds the whole project and runs all tests, with `./mvnw
  verify`. The script calls Maven directly, so that it works even when the
  project does not compile.
- `./mtg build <module>` builds and tests only that module and the modules it
  depends on, for quick checks while working. Before a commit, run the whole
  build.
- `./mtg compile` only checks that the main and the test code compile, with the
  Maven profile `fast`: no test runs, and nothing else is checked.
  `./mtg compile <module>` does it for that module and the modules it depends
  on. Its classes are apart from those of the build, which must never take a
  class that was compiled without its checks for one that is up to date.
- Every other `./mtg` command first runs at least `./mvnw compile`, so that it
  never runs outdated code. If a later phase is needed to produce runnable
  classes, for example because `inject-maven-plugin` runs after `compile`, use
  that phase.
  - Every Maven run of `./mtg` outside `./mtg compile` reaches the same phase,
    `package`. The compiler compiles a module again when the path of a
    dependency changes, and it is the classes of a module before that phase and
    its jar after it.
  - If compilation fails, show the errors, exit with an error, and do not run the
    command.
  - If it succeeds, it prints nothing on stdout, which contains only the output
    of the command. Agents read that output.
  - Keep this step fast, because it runs every time: compile incrementally and do
    not run tests.
  - Several agents may run `./mtg` at the same time in the same worktree. Never
    let two Maven runs write to the same `target` at once: take a lock per
    worktree, and wait for it.
- Each module below adds its own commands when it is developed.

Builds will become long, so a failure must never require a second run just to see
what went wrong. Every time `./mtg` calls `./mvnw`:

- Write the complete Maven output, including full stack traces of failed tests,
  to `.mtg/logs/<command>/<timestamp>.log`, which `clean` does not delete.
- Keep the last 10 logs of each command, so that the compilation before a quick
  command never replaces the log of a long build.
- On failure, print to stderr only what matters: the compilation errors or failed
  tests, with file and line, followed by the path of the log. Never print only
  "build failed".
- On success, `./mtg build` prints a short summary: the number of tests, the
  duration and the path of the log.
- `./mtg build` continues past a failure wherever possible, with `--fail-at-end`,
  so that one run reports as many problems as it can.
- Keep the build fast without checking less: Maven builds the modules that do
  not depend on each other at the same time, and the test classes of a module
  run in parallel where they share no state.

## mtg-rules

Checks for a newer version of the rules and downloads it.

- `./mtg rules` lists the subcommands and exits.
- `./mtg rules sync` downloads the latest TXT version of the Comprehensive Rules,
  linked from magic.wizards.com/en/rules, to `docs/rules/YYYY-MM-DD/rules.txt`,
  if it is newer. The date is the effective date stated in the file. Keep older
  versions. Check the page at most once a day, and never download a version that
  is already there.
- The project records the version of the rules that its citations were last
  checked against. `./mtg rules check` compares it with the latest version, and
  lists the rule numbers cited in the project that disappeared, or whose text
  changed.
- A human may run these commands, but they are primarily an agent's job. When new
  rules arrive, the agent must check every rule number cited in the project and
  update it to the new version without being asked. If the meaning of a rule
  changed, it must also review the code that implements it.
- An agent that finds rules downloaded by someone else, but not yet applied to
  the citations, does the same.
- `./mtg rules show <number>` prints a rule with its subrules, and `./mtg rules
  search "<text>"` lists the rules and glossary entries that contain a text. Both
  read the latest version. Every agent uses them to look up rules, including
  `rules-expert`. If they cannot run because the project does not compile, search
  and read the file in `docs/rules` directly: a broken build is never a reason to
  skip the lookup.
- Cite rules in one consistent, searchable form everywhere. In code, use an
  annotation such as `@Rule("704.5a")`, so that citations can be checked. Put it
  where every module can use it without depending on the download code.
- A test in the normal build fails if a cited rule does not exist in the latest
  version, or if an engine handler cites no rule.

Create two agents with this module:

- `rules-expert` answers rules questions from the latest `docs/rules`, citing
  rule numbers with the relevant wording. It looks up the rules for every
  question with `./mtg rules search` and `./mtg rules show`, follows the
  references to other rules, and never answers from memory. It says so when the
  rules do not settle a question. Its tools are limited to reading files and
  running `./mtg rules show` and `./mtg rules search`: it cannot edit files.
- `rules-updater` runs the workflow above when new rules arrive. It preloads the
  `new-rules` skill.

## mtg-db

Downloads the full Scryfall data into a local, embedded database.

- `./mtg db` lists the subcommands and exits.
- `./mtg db sync` downloads the latest Scryfall bulk data and exits. A failed
  sync leaves the previous data intact.
- `./mtg db fixtures <card name>` and `./mtg db fixtures -s <set>` create or
  refresh the fixtures used by the tests.
- A command that needs the database when there is none says to run `./mtg db
  sync`, and exits with an error. It never starts the download itself.
- Several commands may read the database at the same time, because agents work in
  parallel. Choose a database that allows it.
- Use the Default Cards file and the Rulings file. Never collect cards one by one
  through the API.
- Default Cards also contains printings that exist only in another language. Skip
  them: import only cards whose language is English.
- Respect Scryfall's guidance on how often to download. Gameplay data changes
  rarely, and Scryfall suggests downloading it weekly or after a set release:
  - Reuse the local bulk files for 7 days. During that time, `./mtg db sync`
    makes no request at all. It shows the age of the data and when it can be
    refreshed.
  - If a set has been released since the last download, reuse them for 24 hours
    only. Use the release dates of upcoming sets in the local data to know this
    without making a request.
  - `--force` skips the 7 days, but never the 24 hours, which is the minimum that
    Scryfall asks for. Agents use it only when I ask.
  - After that time, compare `updated_at` in the bulk data list with the local
    copy, and download only the files that changed.
  - These periods start at the last successful check. After a failed one, refuse
    to try again for 10 minutes, so that nothing retries in a loop.
- Bulk files are large. Download them to `.mtg/downloads/` under a temporary
  name, and rename them once complete. Convert and store the cards one at a time
  with the streaming API of `be.imgn.json`; never keep a tree or a list of all
  cards in memory. If Scryfall offers the file as JSON Lines, prefer that.
  Measure the memory a sync needs, and make `./mtg` start the JVM with enough.
- Keep the latest version of each bulk file, so that the database can be rebuilt
  without downloading, and delete older ones after a successful sync.
- Never remove a card from the database, even if Scryfall no longer has it. The
  queries leave such cards out.
- Store every format, and for each card whether it is legal, restricted, banned
  or not legal in each of them. What is out of scope, such as cards that are not
  legal in Modern, is left out by the queries, not by the database.
- The database is one file, whose name never changes. It contains the version of
  its tables. A sync upgrades an older version without losing a card, and a
  version newer than the code is refused.
- When a sync creates the database, or fills an empty one, it says so, with the
  number of cards. Later syncs show how many cards were added, removed by
  Scryfall and changed.
- After a sync, list the cards whose data changed in a way that affects the game,
  such as their oracle text, types or cost, with the old and new values. Changes
  to prices or images do not count.
- Follow Scryfall's API documentation. Every API request needs an `Accept` header
  and a `User-Agent` naming this application. Take download addresses from the
  bulk data list, because they change. Send requests one at a time, at least 100
  ms apart. After an HTTP 429, stop and report it; do not retry within the same
  command.

## mtg-oracle

The model of a card. Every card must eventually be representable in it.

- `CardDefinition` is the root: a complete card as the engine needs it, with its
  name, mana cost, colours, types, power and toughness, loyalty or defense, and
  the model of its oracle text. It supports every card layout, including cards
  with several faces or parts.
- The model of the oracle text expresses what a card means, not its wording: two
  phrasings with the same meaning produce the same model.

### Design

Build the model from algebraic data types: sealed interfaces for alternatives
(sum types) and records for combinations (product types). Elements are immutable,
small, and composed with each other. Make invalid combinations impossible to
represent.

For example, "destroy target creature" and "destroy all creatures" are not two
elements. They are one `Destroy` effect with a different selection of objects. In
the same way, "you gain 3 life" and "you gain life equal to the number of
creatures you control" are one `GainLife` effect with a different amount.
Selections and amounts are then reused by every other effect.

### No null and no String

These two constraints have no exception other than the one stated here.

- The model may NOT contain `null` at all: no nullable component, and no `null`
  inside a collection. Express absence with an explicit alternative of a sealed
  type, or with an empty collection, in preference to `Optional`. Records reject
  `null` when they are built.
- `String` is strictly forbidden in the model, with one sole exception: an
  explicit name, in the sense of the name characteristic defined by the rules.
  Examples are "a card named X", "a token named X" and the name of the card
  itself. Wrap it in a single, generic type, such as `Named`, which is the only
  type in the model that holds a `String`. Do not create one type per kind of
  named thing.
- "No `String`" means no text in any form. `char`, `char[]`, `CharSequence`,
  `StringBuilder`, bytes or numbers that encode text, and any other way to carry
  free text are forbidden in the same way. So are types that could hide text,
  such as `Object`, raw types and unbounded generics.
- Everything else is a typed value: colours, types, subtypes, keywords, kinds of
  counter, zones, steps and so on are enums or sealed types. Where the rules list
  the possible values, take them from the rules and keep them up to date.
- A card that refers to itself by name, as in "Grizzly Bears gets +1/+1", is a
  reference to the object itself, not a name.
- Text is never kept "for later": the wording of a card is not part of the model.
- If a case seems to need any other text, do not add it. Show me the case.
- A test in the normal build inspects every type of the model, and fails if it
  finds a nullable component, or a type that is not allowed. Give it a list of
  allowed types, not a list of forbidden ones: the types of the model itself,
  enums, numbers, booleans and immutable collections of these. The only `String`
  is the single component of the name type. The constants of an enum can have
  values of these types too, such as the colours of a mana symbol.

### Changing the model

Before adding or changing any element, you MUST check whether something that
already exists can be reused or generalised. In this order:

1. **Reuse**: search the sealed hierarchies for an element, or a composition of
   elements, that already expresses the meaning.
2. **Generalise**: if an existing element is close, find what varies and turn it
   into a component with its own type, such as an amount, a selection, a
   condition or a duration. This refactoring is mandatory, see below.
3. **Add an alternative** to an existing sealed interface, if the concept is a
   new case of something known.
4. **Create a new element or hierarchy** only when none of these fits.

- Check against the cards that use a similar phrase in the whole Modern format,
  with `./mtg oracle -f modern --text`, not only against the current card.
- Do not merge concepts that the rules distinguish, even if they look alike.
  Destroying, sacrificing and exiling are different, and so are targeting and
  choosing. Ask `rules-expert` when in doubt.
- Generalise by composing types, not by adding flags, optional fields or strings
  that are only valid in some cases.
- The commit message says which existing elements were considered, and why the
  change was needed.

Refactoring is mandatory as soon as a second case shows that an element is too
specific. For example, the model has `AddOneRedMana`, and a card now adds green
mana. Do not create `AddOneGreenMana`: refactor `AddOneRedMana` into
`AddMana(RED)`, and use `AddMana(GREEN)` for the new card.

- Refactor first, in a commit of its own, then add the new case.
- Migrate every use in the model, the parser, the engine and their own tests.
  Delete the old element. Never keep both forms, not even temporarily or as
  deprecated.
- Never postpone it with a TODO, and never skip it because many cards use the
  element, or because the sets that use it are complete.
- The refactoring must not change what any card does. The card tests pass without
  being modified, because they describe the game and not the model. If one fails,
  the refactoring is wrong.

### Command

`./mtg oracle` shows the oracle text to be parsed, exactly as the grammar
receives it: with the card's own name replaced by `~`, see the pre-processing in
`mtg-parser`. This makes the same phrase look the same on every card. It never
reports parsing status.

- `./mtg oracle` lists the usage and exits.
- `./mtg oracle <card name>` shows the oracle text of that card. Multi-word names
  are quoted.
- `./mtg oracle -s <set>` and `./mtg oracle -f <format>` show the complete oracle
  text of every selected card, in a layout that agents can easily read: plain
  text with a clear delimiter between cards, the card name first, every face
  included, and no truncation, colours or tables.

## mtg-parser

Maps card data to the `mtg-oracle` model. It takes plain card data, including the
oracle text, mana cost and type line, and produces a `CardDefinition`. It does
not depend on `mtg-db`: `mtg-cli` passes it the data from the database, and tests
pass it fixtures.

`./mtg parse` shows the parsing status.

- `./mtg parse` shows how many Modern cards parse, out of how many, and the
  percentage, without listing the cards.
- `./mtg parse <card name>` shows whether the card parses. If it does, show its
  model (`toString` of the `CardDefinition`, over several indented lines). If not,
  show the text that failed.
- `./mtg parse -s <set>` and `./mtg parse -f <format>` show the number and
  percentage of selected cards that parse, followed by the status of each card.
  With `--model`, they show the text and the model of each card instead, so that a
  whole set can be reviewed at once.

A card counts as parsed only if all of its functional text is represented in the
model. The model must match the card exactly, not merely approximately: every
word that has a function changes the model. Never add a raw-text or "unknown" node, or a special case for a single
card, to raise the percentage. A card without oracle text counts as parsed once
the rest of its data is.

Some oracle text has no function under the rules: reminder text, ability words
such as "Landfall", and flavor words. See rule 207.2 and its subrules.

- The parser must recognise this text when parsing, but never represent it in the
  model.
- Recognise it precisely. Take the ability words from the list in the rules, and
  update them when the rules change. Flavor words are not listed there, so keep
  an explicit list of them.
- Never treat any words before a dash as decorative. Keyword abilities, modes,
  Saga chapters and costs are written in a similar way, and they do have a
  function.
- `./mtg parse <card name>` lists the text that was recognised but left out of
  the model, separately from the model.

### Pre-processing

The ONLY pre-processing allowed before the grammar is to replace the card's own
name with `~` where the card refers to itself. Nothing else: no change of case,
no removal of reminder text, no change to punctuation, whitespace or symbols, and
no splitting. The grammar handles all of that.

Read what the rules say about names and about an object referring to itself
before implementing this. Be careful, because the replacement is easy to get
wrong:

- **Full name**: replace each occurrence of the card's full name, matched as
  whole words. A possessive keeps its ending, as in `~'s`.
- **Short names**: a legendary card often refers to itself by a shorter form of
  its name. A card named "John, the Great" may call itself "John". Replace a
  short form only when it is a leading part of the card's full name, it is
  matched as whole words, and it can only mean the card itself in that sentence.
- **Never replace a name used as a name**. In "cards named X", X stays a name
  even when it is the card's own name, as on a card that counts other cards with
  its name. It becomes a `Named` in the model, not a self-reference.
- **Never replace when the short form may mean something else**: a subtype, such
  as a planeswalker type that is also the first name of the card, part of another
  card's name, or an ordinary word. When in doubt, do not replace. The card then
  fails to parse and is reported, which is better than a wrong model.
- **Cards with several faces or parts**: each face is processed with its own
  name. The name of another face, or of any other card, is never replaced.
- Replace the longest form first, so that a short form is never replaced inside
  the full name.
- `~` is parsed into the same model element as "this creature", "this permanent"
  and similar phrases, which the grammar handles itself.
- If the oracle text of a card already contains `~`, fail and report it.
- If a card refers to itself in a way that these rules do not cover, do not add a
  special case for it. Show me the card.

Keep this step in one small, separate class with its own tests. Find real cards
for each case above in the card data, and keep them as test cases, including
cards where a replacement must NOT happen. `./mtg parse <card name>` shows the
text after this step, and `./mtg parse -s <set> --short-names` lists the cards
where a short form was replaced, so that they can be reviewed.

### Grammar

The parser MUST be built with the dot-parse library, `com.google.mug:dot-parse`,
in its latest version. Do not parse oracle text with regular expressions, string
splitting, a hand-written parser or another parsing library.

- Before writing any grammar, read its Javadoc
  (google.github.io/mug/apidocs/com/google/common/labs/parse/package-summary.html)
  and the rules for AI agents writing dot-parse code in github.com/google/mug.
  Check that a method exists in the version in use before calling it.
- Write a grammar of small, named parsers that mirror the structure of oracle
  text, such as costs, targets, conditions, durations and effects. Each one
  produces a model element and has its own tests. Reuse them instead of repeating
  a phrase.
- Alternatives are tried in order, so the order matters. Keep it explicit in the
  grammar, with the more specific alternative first, and factor out common
  prefixes. Do not assemble alternatives through `@IntoSet` or `@IntoMap`.
- Read everything once. When alternatives begin with the same phrase, parse that
  phrase, and then an `anyOf` of what can follow it, each as a function of what
  came before. This matters most for texts within texts, such as an ability that
  gives an ability: what is read twice at each level takes four times as long at
  two levels and eight times at three. A test limits how often the parser looks
  for each word. Parse every list with the helper `Lists`.
- Parsers always consume input, and left recursion is not supported. Follow the
  library's own idioms for optional parts, recursion and whitespace.
- Always parse the whole text. When it fails, use the position reported by the
  library to show the text that failed.
- If dot-parse cannot express something, show me the case instead of working
  around the library.

## Card lists

`./mtg oracle` and `./mtg parse` accept the same options, with the same
behaviour. Implement them once.

Selecting cards:

- `-s <set>`, `--set <set>`: the cards of a set, by set name or code.
- `-f <format>`, `--format <format>`: the cards of a Magic format, such as
  `modern`, according to Scryfall's legalities. Leave out cards that are banned in
  the format; restricted cards are legal.
- With both, select only the cards that match both. Each card appears once,
  however many printings it has.
- An unknown set or format is an error that suggests the nearest one.

Filtering and sorting the selection. These can be combined:

- `--unparsed`: only cards that do not parse yet.
- `--text "<text>"`: only cards whose oracle text contains exactly this text,
  case insensitive. It searches the text as shown, so `--text "~ deals"` finds
  every card that deals damage itself.
- `--raw`: with `./mtg oracle`, show the original oracle text instead.
- `--by-name`: sort by card name.
- `--by-size`: sort by oracle text length in characters, ascending. Ties are
  sorted by name.

The two sort options are mutually exclusive. Filters and sort options require a
set or a format. Using any of these options with a card name is an error with a
clear message. With filters, `./mtg parse` still computes its percentage over the
whole selection, and separately shows how many cards matched.

## mtg-engine

The way to play a game. `mtg-parser` builds each `CardDefinition`; `mtg-engine`
consumes it and must make each card do exactly what it says. Its main code
depends on `mtg-oracle`, never on `mtg-parser` or `mtg-db`. Its own tests build
models directly; tests that start from real cards belong in `mtg-engine-tests`.

The rules are interpreted here, always from their text and never from memory. See
"Nothing from memory" above.

The first goal is a small engine that works and that other agents can easily
extend.

### Objects

- Store every object, as defined by the Comprehensive Rules, so that objects can
  be filtered by zone, characteristics, controller, owner and so on.
- Recommended: a `CardId` identifies a physical card, and an `ObjectId`
  identifies an object in the game.
- An object may or may not represent an actual card. Tokens and abilities on the
  stack have no card; a melded permanent has more than one.
- An object that changes zones becomes a new object with a new `ObjectId`,
  subject to the exceptions in the rules. Its `CardId` stays the same.
- Filters use current characteristics, after continuous effects, not the printed
  ones. Keep last known information for objects that have left a zone.

### Players

Start with two-player games, but never assume exactly two players.

- Model players as an ordered list in turn order. Do not use "the other player":
  effects refer to each opponent, a target opponent or a chosen one.
- Priority and simultaneous choices follow turn order from the active player.
- Each attacker records which player, or which permanent, it is attacking.
- A player losing does not in itself end the game: check whether it is over.
- Multiplayer variants and their special rules are out of scope for now.

### Base features

- Turns, with every phase and step.
- Priority, the stack, casting spells, activating abilities, paying costs, and
  state-based actions.
- Combat: declaring attackers and blockers, and damage.
- Players winning and losing, and draws.
- All zones, working as the rules define them.
- An event manager. It supports triggered abilities, and replacement and
  prevention effects that change an event before it happens. A bus that only
  announces what has already happened is not enough.
- A queryable event history, for cards such as "if X happened last turn". It
  records objects as they were when the event happened.
- The layer system for continuous effects, complete from the start, including
  timestamps and dependencies.

### Extension and control

- Adding support for a model element should be a local change: one obvious place
  to implement it and one to test it.
- A model element without an implementation must never be silently ignored.
  Handlers are contributed through `@IntoMap`, keyed by model type. The model's
  hierarchies are sealed, and a test fails if an element has no handler. At
  runtime, a missing handler fails explicitly and names the element.
- The engine never reads input or prints. It asks for player decisions through an
  interface, so that tests, a CLI or an AI can play.
- Randomness is seeded, so the same seed and decisions replay the same game.

### First milestone

An automated test plays a complete two-player game, from opening hands to a win,
with lands, creatures and a few simple spells, all of them real cards from the
first set. Focused tests cover each base feature, including layer interactions
and history queries. An interactive way to play is not part of this milestone.

## mtg-engine-testing

A small framework for testing specific cards in the real engine. Some cards are
complex enough to need several scenarios of their own, so writing one must be
quick and reading one must be easy. This module contains the framework;
`mtg-engine-tests` contains the card tests written with it. They are separate
from `mtg-engine` to avoid a dependency cycle.

A test sets up a situation, plays it, and checks the result. For example (the
exact API is yours to design):

```java
@CardTest("Giant Growth")
void bonusLastsUntilEndOfTurn(Scenario scenario) {
  var game = scenario
      .player(ALICE, p -> p.hand("Giant Growth")
                           .battlefield("Forest", "Grizzly Bears"))
      .player(BOB)
      .startAt(ALICE, PRECOMBAT_MAIN);

  game.cast(ALICE, "Giant Growth").targeting("Grizzly Bears");
  game.resolveStack();
  assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(5, 5);

  game.advanceTo(BOB, UPKEEP);
  assertThat(game.permanent("Grizzly Bears")).hasPowerToughness(2, 2);
}
```

- Setup can place cards in any zone and set the active player, the step, life
  totals, counters, tapped state and the order of a library. It supports more
  than two players.
- Setup is the only shortcut. After it, everything goes through the engine as in
  a real game: costs, timing, targets, priority and state-based actions. The
  framework contains no rules logic of its own.
- Cards are named, loaded from fixtures and parsed by `mtg-parser`. Never replace
  a card's text or model in a card test.
- Card tests never refer to the types of the model. They describe what happens in
  the game, so that the model can be refactored without touching them.
- Changes to the framework itself are decided and made in the main session, not
  by the card agents.
- Tests script the players' decisions. An illegal action, a decision the test did
  not answer, or a scripted decision that was never used fails the test. Never
  pick a default silently.
- Tests can also check that something is not possible, such as an illegal target
  or an ability that cannot be activated.
- When several copies of a card are present, a test can tell them apart.
- Provide AssertJ assertions for players, objects, zones, the stack and the event
  history. Characteristics are those after continuous effects.
- A failure shows the state of the game and the events that led to it, so that an
  agent can find the cause without a debugger.
- `@CardTest` names the card being tested.
- The framework has its own tests, including tests that it fails when it should.

`./mtg test <card name>` runs the tests of one card, and `./mtg test -s <set>`
those of a set. Both list the cards that have no test.

`./mtg status` lists the sets in the order of `docs/sets.md`, with the number of
cards, how many parse and how many are verified in the engine, so that a new
session knows where to resume. Derive the verified count from `@CardTest` and the
results of the last test run, which `./mtg build` and `./mtg test` record in
`.mtg/`, not from a list maintained by hand. It says when those results are
missing or older than the code.

Keep the framework small: add to it when a card needs something, not in advance.

## mtg-repo

Checks that the repository as a whole is still consistent with the latest card
data and rules. The aim is to detect problems early, on the machine where they
appear, rather than in GitHub Actions.

`./mtg repo` lists the subcommands and exits. `./mtg repo check` runs every check
and exits with an error if one fails:

- Every card in a completed set still parses with the current card data.
- Every card in a completed set still has card tests, and they pass.
- Fixtures match the current card data.
- Every rule number cited in the project exists in the latest rules, and its text
  has not changed since the citation was last checked.
- The parser's list of ability words, and the values that the model takes from
  the rules, such as subtypes and keywords, match the latest rules.

When it runs:

- It is not part of `./mtg build`, because it needs the synchronised database and
  takes longer. Keep it behind a Maven profile that `./mtg repo check` activates.
- `./mtg db sync` and `./mtg rules sync` run it automatically when they brought
  in something new. The new data is kept even if a check fails.
- Run it before declaring a set complete, and before committing a change to the
  structure of the model or the grammar.

Each failure names the card, fixture or rule, says what changed, and says what to
do about it, so that an agent can act on it. When a card's text changed, refresh
its fixture. If the meaning changed too, update its tests first and then the
implementation.

# Card agents

Create these agents once the engine's first milestone is reached, so that their
instructions describe code that exists.

- `card-test-writer` writes the card tests from the oracle text, the rules and
  Scryfall's rulings, before the card is implemented. It does not read the
  implementation of the card, and it does not change production code. It preloads
  the `write-card-test` skill.
- `card-implementer` implements one phrase or mechanic from end to end: model,
  parser and engine. It never changes a card test, which a hook enforces, nor the
  test framework. It preloads the `change-model` skill, and reports which
  existing elements it considered before adding one.
- `card-reviewer` reviews the finished work with fresh eyes. It looks for oracle
  text that the model or the tests miss, rules that are misapplied, citations
  that do not support the code (it opens every cited rule), special cases for
  single cards, and model elements that duplicate an existing one or could be
  generalised with it. Any refactoring it asks for is done before the work is
  accepted. It cannot edit files.
- `model-reviewer` reviews the models of the cards one by one, as I do: it looks
  for elements that are redundant, vague, misnamed or too specific, checks in the
  rules what each element is, and proposes other shapes. It cannot edit files,
  and I decide about its proposals.

How they work together:

- If `card-implementer` believes a test is wrong, `rules-expert` decides by the
  rules alone, and `card-test-writer` makes any correction.
- Work in parallel only on phrases that are independent, each in its own
  worktree. Decide changes to the structure of the model in the main session
  first, one at a time, because everything depends on it.
- Simple cards do not need the whole sequence. Group cards without text, and
  cards that need no new model element, into one task.

# Card scope

Work through Modern one set at a time, from the oldest set to the most recent.

- A set means that exact set, not its block: Innistrad does not include Dark
  Ascension.
- A set is complete only when every one of its cards parses AND works in the
  engine. Do not start the next set before that.
- Cards from later sets may start parsing early because existing support covers
  their whole text. That is fine, but do not work ahead for them. They still need
  to be verified when their set is reached.
- Order sets by release date, starting with Eighth Edition. Include the sets that
  made cards legal in Modern; leave out reprint-only products, promos and tokens.
  Write the list to `docs/sets.md`, and mark each set there once it is complete.
- Cards banned in Modern are out of scope. A set is complete when every one of its
  Modern-legal cards parses and works.

## Definition of "works"

- At least one card test in `mtg-engine-tests` plays or uses the card. Together,
  its tests check everything its text does, including its choices and conditions.
  Parsing alone proves nothing.
- A complex card gets one scenario for each ability and each notable interaction,
  such as layers, replacement effects, or the card leaving the battlefield
  midway. Use Scryfall's rulings for the card as a source of scenarios.
- Creatures without text may share a parameterised test. Do the same for cards
  whose models differ only in their values. Each card is still named.

## Working on a set

1. Run `./mtg oracle -s <set> --unparsed --by-size` and start with the shortest
   texts. Run `./mtg test -s <set>` to find the cards that already parse but have
   no test yet.
2. Before implementing a phrase, run `./mtg oracle -f modern --text "<phrase>"`
   to see how other cards use it. Design for the phrase, not for the card, but do
   not implement other phrases that only later sets need.
3. Find and read the rules involved, even when they seem obvious. Ask
   `rules-expert` when they are hard to find or to interpret.
4. Check what the model already offers, as required in `mtg-oracle`. If its
   structure must change, decide how in the main session, and do the refactoring
   before anything else.
5. Have `card-test-writer` write the tests, then `card-implementer` make them
   pass.
6. Have `card-reviewer` review the result, and fix what it finds.
7. Run `./mtg test -s <set>`, `./mtg parse -s <set>` and `./mtg build`. Confirm
   that the number of parsed cards rose and that nothing regressed. Commit and
   push.

Always:

- Completed sets must stay complete. A regression blocks all other work,
  including one found by `./mtg repo check` after a sync.
- Never skip, disable or approximate a card to finish a set. If one is blocked,
  tell me the card, the rule involved and what is missing.
- When a set is complete, run `./mtg repo check`, mark the set, commit, push,
  report briefly, and stop so that I can review the model before the next set.

# Boosters and inventory

Added on 2027-01-02, in the owner's words:

> - you handle the card rarity in a print table, this means that some cards are
>   present several times such as the basic lands.
> - you find out how the print sheet for 8th edition was elaborated and that you
>   implement a way to represent a booster using randomisation based on the print
>   sheet.
>
> The goal is to have an accurate reproduction of the distribution system so that
> we can offer boosters containing the cards.
>
> If 8th edition already had foils, this should be handled as well.
>
> A player can acquire boosters, open them, and store the cards in their card
> inventory. Technically the storage for the inventory will be a multi set based
> on the print id.

> There should be a first GUI that show the acquisition of boosters (just a
> button for now), and opening that booster puts the cards in the inventory.

Decided with the owner the same day:

- The GUI uses JavaFX.
- A booster is cut from the real sequences of the print sheets where they are
  known, and from a statistical model of the sheets where they are not. Say in
  `docs/decisions.md` which source gives what for each set, and what is an
  estimate.
