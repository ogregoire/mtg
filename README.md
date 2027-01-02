# mtg

A Magic: The Gathering game in Java. Every card is parsed from its official English oracle text into a model, and an
engine plays that model exactly as the Comprehensive Rules say. The first goal is the Modern format, one set at a time,
starting with Eighth Edition.

## Requirements

- JDK 25 or later, on the `PATH` or in `JAVA_HOME`. Maven comes with the wrapper.
- A network connection for the first build, and for the two `sync` commands.

## Commands

On Windows, use `mtg` instead of `./mtg`.

| Command | What it does |
|---|---|
| `./mtg` | Lists every command |
| `./mtg build` | Builds the project and runs all tests |
| `./mtg compile` | Only checks that the project compiles, while working |
| `./mtg status` | Shows how many cards of each set parse and work |
| `./mtg test "Giant Growth"` | Runs the tests of a card in the engine |
| `./mtg db sync` | Downloads the card data, at most once a week |
| `./mtg rules show 704.5` | Shows a rule of the Comprehensive Rules |
| `./mtg gui` | Opens a window to get boosters, open them and see the inventory; it needs `./mtg db sync` once |

Run a command without arguments to see its subcommands and options. The settings are in [`mtg.toml`](mtg.toml).

## Contributing

Agents start with [`CLAUDE.md`](CLAUDE.md). What the project must do is in
[`docs/requirements.md`](docs/requirements.md), and why it is built this way in [`docs/decisions.md`](docs/decisions.md).
