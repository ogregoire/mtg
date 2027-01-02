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

## 2026-12-30: The engine has a small API, and hides the rest

`be.imgn.mtg.engine.game` holds what a user of the engine needs: `GameFactory`, `Game`, and the decisions that players
make. The package `play` implements them and is not exported. Every game has its own child injector, which hosts
`@GameScoped`, so nothing that changes is shared between games.

## 2026-12-30: Everything that happens is an `Action`

A turn-based action, a cost, an effect or a state-based action only proposes a list of simultaneous `Action`s. `Performer`
lets replacement effects change them, performs them, records the `GameEvent`s and finds the triggered abilities. Nothing
else changes what players can see happen, so no event can escape a replacement effect or a trigger.

## 2026-12-30: The engine asks, and undoes what is illegal

`Decisions` is called while the engine runs, because a choice can come up in the middle of anything. The engine offers
only legal options, checks every answer, and returns to a snapshot of the state when an action turns out to be illegal
(rule 734.1), for example because its cost cannot be paid. A rule that is not implemented has the same effect.

## 2026-12-30: Whole random games as a test

`RandomGamesTest` plays games with random decisions, with a fixed seed for each game. It finds combinations that nobody
thought of, and it shows that every game comes to an end.

## 2026-12-30: The parser reads a phrase first, and resolves its pronouns afterwards

A grammar rule returns a `Phrase`, which becomes a part of the model once its `Scope` is known. The scope numbers the
targets and remembers what was mentioned. "It" and "that player" must have exactly one possible meaning, otherwise the
card fails: guessing would give a wrong model.

## 2026-12-30: Every word of a card must count

`ExactnessTest` removes each word of each card in the fixtures. If the model stays the same, the parser has dropped
something, and the test fails. Only words that repeat what the sentence already says are listed as exceptions.

## 2026-12-30: "Can't be regenerated" is a boolean on `Destroy`

Nearly every card with this wording says it about the destruction right before it, so `Effect.Destroy` has
`canBeRegenerated`, which is true by default. Regeneration shields are then not applied, and not used up (rule 701.19c).
The few cards that say "can't be regenerated this turn" need an effect with a duration, and do not parse yet.

## 2026-12-30: Every card that parses is played

`RealGamesTest` builds two-colour decks from all fixtures that parse, and plays complete games with random decisions. A
card that parses into something the engine cannot play makes it fail.

## 2026-12-30: The decisions of a card test belong to one call

The answers are arguments of the call during which players decide, as in `game.cast(ALICE, "Shock", targeting(BOB))`. An
answer that is missing fails right there, and so does one that nobody needed. The engine also reports a choice with only one
possible answer, with `Decisions.noChoice`, so that a test may name the only legal target. Passing, not attacking, not
blocking and activating no mana ability need no answer: a player who is not mentioned does nothing.

## 2026-12-30: The card tests record their own results

`@CardTest` appends a line for each card to a file that the launcher chooses. `./mtg status` counts the verified cards from it,
so that no list has to be maintained by hand.

## 2026-12-30: Words that contradict the card make it fail

"Creature" in "enchanted creature" adds nothing to the model, so `Wording` compares it with the rest of the card: the
noun after "this" with the type line, the one after "enchanted" with the enchant ability, and the one after "still a"
with the permanents that change. The noun after "that", as in "that creature", is not compared yet: `Scope` only
checks that exactly one object was mentioned.

## 2026-12-30: Repository checks are tests that the build leaves out

`mtg-repo` needs the card database, which a fresh checkout does not have, so it is only built with the Maven profile
`repo`. `./mtg repo check` runs it together with the card tests, and the syncs run it when they bring something new.

## 2026-12-30: The card database never loses a card

The database is built again from the bulk files, and then takes over from the previous one the cards that Scryfall no longer
has. They have `is_current = 0`: they can be found by name, but no list contains them. The tables `format` and
`card_legality` contain the legality of every card in every format, so that scope is a matter of queries only.

## 2026-12-30: The card database is one file, which a sync upgrades

The name of the file used to contain the version of its tables, and a new version started from nothing. That loses the
cards that only the database still has. The file is now always `cards.db`, its version is in SQLite's `user_version`, and
`Schema` contains an upgrade to each version. A sync upgrades a copy, which then replaces the file. It also takes over the
older files with a number, and deletes them once the database has all their cards.

## 2026-12-30: A keyword stands for abilities, and is not one

Rule 113.3 has four categories of abilities, and `Ability` contains only these. A keyword can stand for an ability of any
category, or for several, as modular does (rule 702.43a), so `KeywordAbility` is not an `Ability`. Both are a
`WrittenAbility`, which is what cards contain and what objects gain and lose. `HeldAbility.meaning()` gives the abilities
that the engine activates, triggers and applies, so that this code never needs to know the keywords.

## 2026-12-30: The grammar reads everything once

Alternatives such as "[objects] deal damage", "[objects] get +1/+1" and "[objects] can't block" each read the objects
again. That is a constant factor for flat texts, but it doubles at each level once abilities contain abilities. What comes
first is now parsed once, and what follows is a function of it, as in `Clauses.OF_OBJECTS` and
`Statics.ABOUT_OBJECTS`. The same goes for lists, for which `Lists` contains all the forms. dot-parse calls the skipping
predicate before everything that it looks for, so `ReadingOnceTest` counts these calls: unlike time, they are the same on
each run.

The rule is: the alternatives of one choice begin with different words; what they share is read once, and then the
grammar branches; a named parser reads one thing, and a bigger one is a composition of smaller ones. So a verb is read
once and chooses among what can follow it (`Clauses.IMPERATIVE`), a determiner is read once before the players or the
objects that it can begin (`Clauses.ABOUT`, `References.RECIPIENT`), and "you" is read once before "may". A lookahead
that reads words only to reject them is another reading, and is replaced by a branch.

Four shapes do this:

- **A verb, then what can follow it.** `phrase("can't")` and then a choice between "block" and "be regenerated".
- **A subject once, then its predicate.** "This spell" is read once where the text of an instant begins, and
  `Paragraphs.BEGUN_BY_THIS` then reads "can't be countered", a static ability, or what the spell does. After damage and
  "and", a group is read once: a clause after it makes it the subject of that clause, and otherwise it is one more group
  that is dealt the damage (`Clauses.AND_DAMAGE`).
- **A value that becomes a cost or an effect.** "Sacrifice a creature" begins a cost and an instruction, with two
  models. `Clauses.Act` holds both meanings of the verb and its object, and the words after it choose: a colon makes
  every act a cost (`Activations.AFTER_ACTS`), a period makes it an effect, and "If you can't," after the period makes it
  a cost again. A form that only one side has, such as "sacrifice another creature" or "sacrifice it", has only that
  meaning, and the text fails if the other one is needed.
- **Sentences as steps.** A sentence can change the meaning of the one before it: "You may pay {2}." offers a cost only
  because "If you do," follows. So the instructions are a list of `Clauses.Sentence`, and each `Clauses.Step` adds a
  sentence or changes the last one. "If" is read once (`Clauses.IF`), and what follows it is one choice among the
  condition of the next instruction and everything that is about the sentence before.

The words that the model drops, such as "creature" in "enchanted creature", are reported by the parsers that read them,
to the `Mentions` that `Wording.reading` binds to a `ScopedValue` around the one parse of a face. This is not global
state: the value exists only inside that call and on its thread, two parses never share it, and a parser that runs
outside of it reports nothing.

`DistinctBeginningsTest` enforces it. `GrammarWalk` reads every choice of the grammar by reflection, and the test fails
when two alternatives of a choice begin with the same first word, or with the very same parser. The choices that still
do are listed in its `KNOWN`, each with the reason, and a second test fails when a listed word is no longer shared: the
list can only shrink. The check does not see two different parsers that read the same words without a literal text.

The same mistake hides in a sequence: a sentence, then optionally "If …", then an instruction that can begin with "If".
So the walk also finds every optional or repeated part that is followed by something with the same first word, through
the sequences, the choices and the recursive rules of dot-parse, and `KNOWN_FOLLOWING` lists the places that remain, in
the same way. Most of them are the comma, "and" or the period that ends a list, which the words after the list read
again. The walk cannot see what follows a parser that a function creates while the text is read, as `flatMap` does.

## 2026-12-30: Mana symbols are enums

Rule 107.4 lists every mana symbol, and only the numbers have no end. So `Generic` is the only record, and the others are
constants, which excludes symbols that don't exist, such as {3/W}, and two values for the same symbol. `ManaType` is
itself a `ManaSymbol`, because {W} to {C} are exactly the types of mana. The names of the constants differ from each
other over all the symbols, so that a dump of a cost is clear without the names of the types. Each constant holds its
colors, so `ModelTypesTest` allows the constants of enums to have final values of the types that the model allows.

## 2026-12-30: The tap symbol is Tap[This]

Rule 107.5 says that {T} means "Tap this permanent", but a creature that has just arrived can still be tapped for a cost in
words, and not for the symbol (rule 602.5a). No card legal in Modern says "Tap this creature" as a cost in words, so a cost
that taps `This` always comes from the symbol. "Tap an untapped creature you control" taps `Chosen` permanents. Fishing
Pole's "Tap Fishing Pole" is about the Equipment that gives the ability, so it is not `This` either. The costs `Sacrifice` and
`Discard` have a selection in the same way.

## 2026-12-30: A zone change has two places

A `ZoneChange` had sets of zones, so "enters" listed all the zones but one, and a token, which comes from no zone, matched
only if all of them were there. Each side is now a `Place`: a `Zone`, or `ANYWHERE` if it does not matter. That also keeps
"into a graveyard from anywhere" apart from "from the battlefield", as rule 603.6c asks.

## 2026-12-30: The size that an effect sets or adds

`SetPowerAndToughness` and `AddPowerAndToughness` have a `Size`: `Each` for one amount for both, `PowerAndToughness` for two
different ones, and `Power` for only the power. "Power and toughness are each equal to the number of cards in your hand" is
thus counted once. `PowerAndToughness` refuses two equal amounts, so each text has one model. Only a size that is set can be
`Power`, because "+1/+0" says both.

## 2026-12-30: One element for the damage that a source deals

`DealsDamage` has the sources, the recipients and the kind of damage, instead of one element for players and one for
objects, as the engine has. If the text names the recipients, each of them is an event of its own; without them,
`ANYTHING`, all that a source deals at once is one event (rule 603.2c). `IsDealtDamage` stays apart, because it takes
together what several sources deal to one permanent. The model does not say that only creatures, planeswalkers and battles
can be dealt damage: that is rule 120.1a, which the engine applies.

## 2026-12-30: An amount is a quantity

A plain number already means exactly that many, so `Quantity` has no element that says "exactly": an `Amount` is a `Quantity`.
Only the elements that let the player choose how many, `UpTo` and `AnyNumber`, are separate. They are not amounts, so an
effect cannot deal "up to 3" damage.

## 2026-12-30: A destination names its zone and its player

"To its owner's hand" is `Hand[OwnerOf[…]]`, and "to your hand" is `Hand[You]`, so that the model says what the card says.
Exile has no player, because all players share it. The engine still moves every card to the zone of its owner (rule 400.3).
When several objects have "their owners", the group is `Each[…]` and `It` is each of them as it moves.

## 2026-12-30: The hand, graveyard and library of a player are one element

"Your hand" is `Hand[You]` everywhere: where cards are chosen, counted or moved from, and where they go. Before, it was a zone and
a filter on the owner in one place, and a destination in another. `GRAVEYARD` alone still means the graveyard of any player.

## 2026-12-30: Cards are named after how they became known

`Found` is only what a search found. `Revealed`, `LookedAt` and `ChosenCards` are separate, because a card can use two of them at once:
Coercion reveals a hand, and discards the card chosen from it.

## 2026-12-30: A chosen value takes the place of a value

"Of the chosen type" is the usual filter with `ChosenCreatureType` as its subtype, as `ChosenColor` and `ChosenCardName` are a color and
a name. The filter says what is compared, so that players can also choose values that are not characteristics (rule 607.2d).
Each kind of value has its own effect, `ChooseColor`, `ChooseCreatureType` and `ChooseCardName`, so that one can take a
restriction later, such as "other than Wall". `Characteristic` is only for what objects have in common.

## 2026-12-30: Revealed cards are shown until the effect is complete

`Game.canSee` includes the cards that a spell or ability reveals, or lets a player look at (rules 701.20a and 701.20e). They stay
visible until all its instructions are followed, or until they become new objects. Rule 701.20a only asks for the parts that
the card is relevant to, but everybody has seen the card by then, so showing it a little longer tells nobody anything new.

A shuffle makes the cards that a player saw in the library new objects (rule 701.20d), which includes a searched library. The cards that
the search found stay the same objects, because rule 701.24b leaves them out of the shuffle.

A card whose ability is activated in the hand is revealed until the ability leaves the stack (rule 602.2a). Two parts of rule
701.20a have no card yet: a cost that reveals a card, and an ability that triggers when a card is revealed. Neither is in the model,
so such a card does not parse.

## 2026-12-30: "As this enters" adds effects to the event

A replacement effect replaces an event completely or partially (rule 614.1). `DoInstead` is the complete case. `DoAlso` is the
partial one: the event still happens, with effects as a part of it, so "As this enters, choose a creature type" is the usual
`ChooseValue` in a `DoAlso`. The engine only does a choice of a value there, and fails explicitly for other effects.

## 2026-12-31: "It can't be regenerated" is an effect of its own

`Destroy` no longer says whether regeneration can replace it. The sentence "It can't be regenerated" is the effect
`CantBeRegenerated`, after the `Destroy`, as on the card. Such an effect must exist before the destruction (rule 614.17a), and
later text may change the meaning of earlier text (rule 608.2c), so the engine applies it before it follows the instructions
that contain it, and ends it when they are all followed. "Can't be regenerated this turn" will be a continuous effect with a
duration, with the first card that needs it.

## 2026-12-31: Names and parameters after the review of the models

- `Counter` counters a spell or an ability (rule 701.6a), so its name does not say "spell".
- `Search` names the library, `zone=Library[player=You[]]`, as every other element does.
- Where an element is about spells by itself, such as `SpellCast` or `CantBeCountered`, its filter does not repeat `SPELL`. The
  filter stays for objects on the stack, where abilities are too.
- `Exists[objects]` says "you control a creature"; `Compare` is for real numbers. `DuringTurnOf[player]` says "during your
  turn", where `During` listed every part of the turn. "Untapped" is the filter `UNTAPPED`, not the negation of `TAPPED`,
  because the status has two named values (rule 110.5). "That much" is `EventAmount`, so that it does not share a name
  with the selection `FromEvent`.
- Paying during resolution is a condition, not an effect: `If[condition=Pays[player, cost], …]` for "you may pay. If you do",
  and `If[condition=Unless[condition=Pays[…]], …]` for "unless its controller pays" (rules 118.12 and 118.12a). The effect
  `Pay` had two lists of which one was always empty. `Pays` makes a player act, so it only works where instructions are
  followed, and fails explicitly anywhere else.
- One `Discard[players, what]`. `what` is a `Discarded`: `CardsOfChoice[amount]` for "discards two cards",
  `CardsAtRandom[amount]` for "at random" (rule 701.9b), or any selection of objects, such as `ChosenCards[]`, for "discards
  that card". The same shape, an effect with a sealed "what", is the one to use when one verb takes several kinds of object.
- `Sacrifice[players, what]` like `Discard`: `what` is a selection, as in "sacrifice this creature", or
  `PermanentsOfChoice[quantity, permanents]`. The interface is `Sacrificable`, because `Sacrificed[]` already refers to what
  a cost sacrificed.
- A source "of your choice" says its colour once, in `ChooseSource`. The engine remembers what the choice required and
  checks it again when the source would deal damage (rule 609.7b).
- "Put them back in any order" after "look at the top cards of your library" names `Library[player=You[]]`.
- `Count` counts any `ObjectSet`: the objects of a kind in a zone, or a selection. `SizeOf` is gone. `Chosen` chooses among an
  `ObjectSet` too. `MovedTo[zone]` says the direction, and only refers to the objects that are still there, which is what
  "the exiled cards" means.
- Every number of a card is an `Amount`, also in `NeedBlockers`, `MultiplyDamage`, `LowerLifeTo` and `DamageLowersLife`, whose
  threshold is `below`.
- The event `Discard` names the player who discards, so that "that player" is `FromEvent[role=PLAYER]`; the same for a
  permanent returned to a player's hand. `CausedBy[event, cause]` says which spells and abilities cause the event; the
  engine only knows the controller of a cause, and fails explicitly for any other filter.
- `Battlefield[entering=[…]]` lists only what the card says about how the object enters: `Tapped[]`, and
  `UnderControlOf[player=…]`. With nothing listed, the engine applies the rules: untapped (rule 110.5b), under the control
  of the player who puts it there (rule 110.2a), who is the player who chose it, or else the controller of the effect.
- `Delay[ability, duration]`: `duration=None[]` is a delayed ability without a stated duration, which triggers only once
  (rule 603.7b). It replaces `uses=ONCE`.
- `Regenerate[objects]` is the keyword action (rule 701.19a). The engine creates the replacement effect that the rule
  describes; the model no longer spells it out.
- Instructions have `subjects`, and effects refer to them as `Subject[index]`. A target is one kind of subject:
  `Target[quantity, kind]`, chosen when the spell is cast. Anything else is a selection that later words refer back to,
  such as "They can't be regenerated" or "that creature" in a delayed ability; it is fixed the first time that the
  instructions use it, and before a delayed ability is created. `Earlier` and `TargetSpec` are gone. In the engine, the
  frame still holds the chosen targets by their order, and its memory holds the subjects and what was fixed.
- "If that card …" about a card that the instructions were to reveal, find, look at or let a player choose, when there
  is no such card, is neither true nor false: the engine follows neither branch. The model therefore has no guard that
  the card does not print (Vexing Arcanix with an empty library).
- `Current` is split into `CurrentPlayer` and `CurrentObject`. `Reveal` names the player who reveals, as `Look` does.
  "Each other player may put a creature card …" (Hunted Wumpus) is a `May` around the same `Move` as Elvish Piper:
  with several players, each decides in turn order, and those who do it do it at the same time (rule 101.4), with
  `CurrentPlayer` for each of them. Damage to "each creature and each player" is one portion whose recipients are
  `Together[…]`. `AddPhases` says after which phase: `after=THIS_MAIN_PHASE`.
- `CantAttack[creatures, when]` and `CantBlock[creatures, when]`: `when` is `Always[]`, or `Unless[…]` for "can't
  attack unless …", and it is checked as if the creatures were already declared (rules 508.1c and 509.1b). Being
  blocked has its own elements: `CantBeBlocked[creatures]`, `CantBeBlockedBy[creatures, blockers]` and
  `CantBeBlockedExceptBy[creatures, blockers]`. `Condition.Not` is gone; nothing printed it.
- One `PreventDamage[damage]`: `All[]`, `Part[amount]` for "prevent 1 of that damage" each time, and `Total[amount]`
  for "prevent the next 3 damage", which ends when it prevented that much (rule 615.7). In a damage event, "any target"
  is the subject itself: `recipients=Subject[index=0]`.
- "One mana of any color that a basic land you control could produce" is `AddMana` with
  `mana=AnyColorProducibleBy[permanents]`; `AddProducibleMana` is gone. `CostMore` and `CostLess` take the mana as the
  card prints it, `{3}`; the engine changes generic mana only and fails on anything else.
- "Any other player may pay 2 life" is `Pays[player=AnyOf[players=Except[…]]]`: the first who pays is enough. `Pays`
  for several players without `AnyOf` fails. "You have shroud" is `PlayersHave[players=You[], keyword=SHROUD]`. Mind
  Bend has no "choose" effect that the card does not print: `ReplaceWord[kinds]` says which words, and the controller
  chooses both as the effect starts.
- `Move[objects, from, destination]`: `from` is where the objects must be, as in "return this card from your
  graveyard", and `ANYWHERE` when the card names no zone. An ability that moves its own card functions in that zone
  (rule 113.6m).
- `Each[objects]` takes the objects of a group one at a time, and `Each.It` is the one it is at; `CurrentObject` is
  gone, because nothing said what set it. "Other" is `Other[than]`. The selection of players that was `Each` is
  `EachPlayer`. "Their owners'" about a subject is `OwnerOf[Subject[…]]`, without `Each`.
- `CostMore` and `CostLess` have a `when`, and their spells are a selection: "Each spell costs {3} more to cast except
  during its controller's turn" is `Each` spell, `Unless` it is the turn of the controller of `It`. The exception is no
  longer folded into a filter on the spells.
- `DealDamage[source, damage]` is the only effect for "deals damage", and the sealed `Damage` says what damage: `To`
  an amount to recipients, `Divided` among targets, or `AllOf` several amounts at the same time. `DamagePortion` and
  `DealDividedDamage` are gone.
- `Move` has no `from`: nearly every card printed "anywhere" there, beside objects that already say their zone. "This
  card from your graveyard" is the selection `In[zone, objects]`, which is also "the rest" of revealed cards. `Objects`
  keeps its required zone: every description has exactly one (rule 109.2), and a zone as a filter could be forgotten.
- `AddMana[player, mana]`: the sealed `ProducedMana` says which mana, as the card prints it. `Symbols` keeps the printed
  symbols in their order, `OneOf` chooses between groups of symbols, `AnyOneColor` and `AnyCombination` carry the printed
  number. The amount beside a type of mana is gone: it counted symbols that the card prints. `OfColor`,
  `DifferentColors`, `AnyTypeProducibleBy`, `AnyTypeProducedBy` and `ForEach` exist for wordings of later sets; the
  parser does not read them yet and the engine fails explicitly on them.
- Prevention is `Prevent[damage, amount, uses]`, its own continuous effect as in rule 615.1, and no longer a kind of
  `Replace`. `damage` is the damage that it watches for and `amount` is how much of that damage: `All`, `Part` or
  `Total`. `Replace[…, replacement=PreventDamage[damage=All[]]]` read as if all damage were prevented.
- `OnTop` and `OnBottom` say the order of several cards: `ANY`, which the owner chooses (rule 401.4), or `RANDOM`. `ANY`
  is also printed where the card names no order, because the rule makes it true there; there is no value for "not said".
  The parser does not read "in a random order" yet.
- `DoesntUntap[affected, when]` says when the permanents don't untap, as the card does: "during its controller's untap
  step" is `when=During[part=Step[step=UNTAP], player=ControllerOf[objects=It[]]]`, in which `It` is the permanent. The
  engine implements only the untap step; another `when` would also stop the effects that untap, and fails explicitly.
- `During` names one step or one phase: `part=Step[step=UPKEEP]` or `part=Phase[phase=COMBAT]`. A bare `UNTAP` did not
  say which of the two it was.
- The beginning of a step and of a phase are two events: `StepBegins[step, player]` and `PhaseBegins[phase, player]`,
  in place of `TurnPartBegins`. The parser reads only steps for now.
- One `CantBeBlocked[affected, by]` for every "can't be blocked": `by=Anything[]`, `Matching[filter]` ("by Walls"),
  `AtLeast[amount]`, `MoreThan[amount]` ("by more than one creature", not read yet) and `Except[blockers]` around
  `Matching` or `AtLeast` ("except by Walls", "except by three or more creatures", menace). It replaces `CantBeBlockedBy`,
  `CantBeBlockedExceptBy` and `NeedBlockers`, whose name was not the card's.
- The events "enters" and "dies" have their own words, as in rules 603.6a and 700.4: `Enters[objects]` and
  `Dies[objects]`. `ZoneChange[objects, from, to]` stays for the events whose card names the zones, such as "is put into
  a graveyard from the battlefield". The action stays `Move`.
- A reference to objects that are already known (`This`, `Enchanted`, `Subject`, `FromEvent`, `It`, `Revealed`,
  `ChosenSource`, …) is itself a description that only those objects match: `Enters[objects=This[]]`, not
  `Enters[objects=Among[objects=This[]]]`. References to players are not. `Among` stays in the model for a selection
  that is not a reference, which only the engine builds; no card prints it.
- "Play with … revealed" is `PlayWithRevealed[cards]`, which names the cards as `Reveal[player, cards]` does: the hands
  of Telepathy are `Every[Objects[zone=Hand[player=EachPlayer[group=OPPONENTS]], …]]`, and the top card of a library
  will be a `Top[…]`. It replaces `HandsRevealed[players]`. The name is accepted for now.
- "The exiled cards" and "cards exiled this way" are `Exiled[]`: the cards that this spell or ability exiled and that are
  still in exile, next to `Sacrificed[]` and `Revealed[]`. A subject was considered: the engine can follow it into
  exile, but the set must shrink as cards leave exile, which needs `In[zone=EXILE, objects=Subject[…]]` everywhere.
  `MovedTo[zone]` stays for the cards put into a library, until Teferi's Puzzle Box is reviewed.
- The rules give each kind of attachment its word, and the model keeps it: `Enchanted[]` for what an Aura is attached
  to (rule 303.4b), `Equipped[]` for what an Equipment is attached to (rule 301.5a). Each refers to whatever the
  permanent is attached to, even when it is no longer an Aura or an Equipment (rules 303.4m and 301.5f). "Is
  equipped" is a state, `IsEquipped[object]`, which only an Equipment gives; "attached to it" is the filter
  `AttachedTo[object]`; "attach" and "unattach" are the effects `Attach[objects, to]` and `Unattach[objects]` (rule
  701.3).
- Equip, affinity and entwine are keywords with a parameter, as `Enchant` is: `Equip[cost]` (rule 702.6a),
  `Affinity[permanents]` (rule 702.41a), `Entwine[cost]` (rule 702.42a). An activated ability or a `CostLess` would
  say the same but lose the card's word.
- "As an additional cost to cast this spell, …" is a written ability of its own, `AdditionalCost[cost]` (rule 118.8),
  beside the abilities and the keywords. What was paid is referred to as usual: `Sacrificed[]`.
- "{3}, {T} or {R}, {T}: …" is one ability with one cost, `Cost[components=[Either[costs=[…, …]]]]`. Two abilities
  were refused: the card prints one, and a limit such as "activate only once each turn" would count wrongly.
- "You may" governs every action that follows it in the same sentence without a subject of its own: "you may search
  your library for a basic land card, put that card onto the battlefield tapped, then shuffle" is one `May` (rule
  603.5). Anything else after "you may" in a sentence is unclear and fails.
- Counters keep the name that the card prints: `CounterKind.Marker` lists LOYALTY, DEFENSE, CHARGE, FATE and FLOOD
  (rule 122.1), and a +X/+Y counter stays `PowerToughness[power, toughness]`. "A counter" of any kind, in the cost of
  Power Conduit, is `AnyKind[]`. A set of names was preferred to text, which the model forbids.
- "Remove … counters from …" is `RemoveCounters[objects, amount, kind]`, as a cost and as an effect, the mirror of
  `PutCounters`. Its amount is an `Amount` or `All[]`, the sealed `Removed`, as `Prevented` is for damage. "Put a
  counter on it or remove one from it" is a `ChooseOne` of the two.
- "The number of charge counters on this artifact" is the amount `CountersOn[objects, kind]`; "five or more" is a
  `Compare` of it. "With a fate counter on it" is the filter `WithCounter[kind]`, and "without" is `Not` of it.
- `Exiled[]` also means the cards that the other abilities of the same object exiled, which rule 607.2a links, and
  "cards exiled with this artifact" is `ExiledWith[object=This[]]`. The engine remembers for each object the cards
  that its abilities exiled, until they leave exile or the object becomes a new object (rule 400.7).
- A player who says yes to "you may pay" must pay: the engine refuses the answer as an illegal action when the cost
  can't be paid (rule 118.3), instead of accepting it and doing nothing. Mana abilities can still be activated while
  paying (rules 118.3c and 605.3a), so an empty mana pool does not forbid saying yes.
- What players can't do is said with the card's verb, each with a sealed "what" (pattern 1):
  `CantCast[players, spells]`, whose spells are `Matching[filter]` or `MoreThanEachTurn[amount]`;
  `CantLose[players]` and `CantWin[players]` (rules 104.2b and 104.3b); `CantBeActivated[sources, abilities]`, whose
  abilities are `Any[]`, `ManaAbilities[]` or `Except[abilities]` (rule 602.5). One `Cant[action]` was refused: each
  has its own parameters. `CantWin` changes nothing in the engine yet, because no effect of the model makes a player
  win and rule 104.2a overrides it when the opponents have left.
- "If that spell is countered this way, exile it instead of putting it into its owner's graveyard" is an
  `Apply[Replace[event=Countered[objects], replacement=MoveTo[zone=EXILE], uses=ONCE], duration=None[]]` after the
  `Counter`. The engine applies it before the countering and ends it with the instructions, as rule 608.2c says of
  later text that modifies earlier text. A destination in `Counter` was refused: the card says "instead".
- "Shuffle their hand and graveyard into their library" is `ShuffleInto[players, cards, library]` (rules 701.24c and
  701.24d). A `Move` followed by a `Shuffle` was refused: the library is shuffled even when no card is put into it,
  and the card uses one verb.
- "During target player's next untap step" is the condition `DuringNext[part, player]`, the sibling of `During`. The
  effect that holds it has no duration, `None[]`, and the engine ends it when that step or phase ends.
- Smaller words of Mirrodin reuse what exists. "Your first main phase" is `PhaseBegins[phase=PRECOMBAT_MAIN]` (rule
  505.1a). "Add {B} for each …" is `ProducedMana.ForEach`. "Protection from artifacts" is
  `Protection[quality=OfType[…]]` (rule 702.16a). "Becomes blocked by an artifact creature" is `Block[blockers,
  attackers]` (rule 509.3d), and "that creature" is `FromEvent[role=OTHER_CREATURE]`, which the ability knows from the
  moment it triggers. "This creature or another artifact" is `AnyOf[This[], AllOf[Other[than=This[]], …]]`. "Becomes
  a 3/3 creature that's still a land" without a duration is an `Apply` with `INDEFINITE` (rule 611.2a). "Where X is
  this creature's power" puts the `StatOf` where X was. "You may have target opponent lose 1 life" is a `May` of
  "you" around what the opponent does.
- "At the beginning of each upkeep", "each end step" and "the end step" are `StepBegins[step, player=ActivePlayer[]]`:
  the text names no player, and a step belongs to the turn of the active player (rule 102.1). "Each player's upkeep"
  and "each opponent's upkeep" keep `EachPlayer[group]`, so the word "player's" changes the model, and "that player"
  is only known there. Reading both as `EachPlayer[ALL]` was refused: `ExactnessTest` then reports "player's" as
  ignored. "Each player's first main phase" is `PhaseBegins[PRECOMBAT_MAIN, EachPlayer[ALL]]` (rule 505.1a).
- "Whenever you're dealt damage" and "whenever an opponent is dealt damage" are `IsDealtDamage[recipients]`, whose
  field is now `DamageRecipients`, as in `DealsDamage`: `Players[players]`, or `Objects[BATTLEFIELD, filter]` for a
  permanent. All that one player is dealt at once is one event, and "that many" is its total (rule 603.2c). A second
  element for players was refused: the card uses the same words for both.
- "Unless an opponent was dealt damage this turn" is `Unless[Happened[event, period]]`. `Condition.Happened` is the
  sibling of the filter `Did[event, period]` for an event that is not about the object described (rule 608.2i). A
  `Compare` of a count of events with 1 was refused: the card counts nothing.
- "Pays {1} for each artifact you control" and "pay {1} for each +1/+1 counter on it" are
  `CostComponent.ForEach[count, cost]`, counted when the cost is paid (rules 118.1 and 608.2h). "Costs {1} more to
  cast for each artifact its controller controls" is `CostMore[spells, mana=CostChange.ForEach[count, mana]]`:
  `CostChange` is a `ManaCost` or a `ForEach` of one, counted for each spell (rule 601.2f). "Add an amount of {G}
  equal to this creature's power" is `ProducedMana.AmountOf[amount, mana]` (rule 106.4). Reusing
  `ProducedMana.ForEach` was refused: the card says "an amount of … equal to", not "for each", and `ForEach` counts
  objects. "Adds {C} for each artifact they control" reuses `ProducedMana.ForEach`.
- "This creature can't attack or block unless you pay …" is `CantAttack[This[], when=Unless[Pays[You[], cost]]]` and
  the same `CantBlock`. The engine asks for the cost as attackers and blockers are declared (rules 508.1h and
  509.1d), and a creature that would cost something need not attack or block to satisfy a requirement (rules 508.1d
  and 509.1c). A new restriction with a cost was refused: `Unless[Pays]` already says it.
- "Whenever a permanent becomes untapped" is `BecomesUntapped[objects]`, the sibling of `BecomesTapped` (rules 603.2e
  and 701.26b): only a permanent that was tapped becomes untapped. "Target card named Groffskithur" is the existing
  `WithName[Named[…]]` (rule 201.2); the grammar reads a name whose words all begin with a capital letter, and fails
  on any other.
- "Untap it", after "whenever you cast an instant or sorcery spell, this creature gets +1/+1", is about the creature:
  only a permanent can be untapped (rule 701.26b), so the spell that was cast is not a candidate for "it". "Enchanted
  creature" is accepted when the Aura can enchant a creature, as in "Enchant creature or Vehicle" (rule 303.4a).
- `CantWin` still changes nothing: the only way in which the engine lets a player win is rule 104.2a, which
  overrides it. Every way to win goes through `RuleEffects.canWin(board, player, Victory)`, an exhaustive switch, so
  that an effect of rule 104.2b cannot be added without deciding there what `CantWin` does.
- The imprint cards refer to "the exiled card" with the existing `Exiled[]` (rule 607.2a; "imprint" is an ability
  word, rule 207.2c). What another object has in common with that card is the existing filter `SharesWith`, whose
  `Characteristic` gains `CARD_TYPE`, `MANA_VALUE`, `POWER` and `TOUGHNESS`: "that shares a color with the exiled
  card" is `SharesWith[COLOR, Exiled[]]`, "a land with the same name as the exiled card" is `SharesWith[NAME, …]`
  (rule 201.2a: the same name is a name in common), "that shares a color or mana value with" is an `AnyOf` of two,
  and "protection from each of the exiled card's card types" is `Protection[quality=SharesWith[CARD_TYPE,
  Exiled[]]]` (rule 702.16a). A filter `OfTypesOf` was refused: it says the same as `SharesWith`.
- "Has the power, toughness, and creature types of the last creature card exiled with it. It's still a Shapeshifter."
  is `Modify[This[], [HaveCharacteristics[characteristics=[POWER, TOUGHNESS, CREATURE_TYPE], of=LastExiled[cards=…]],
  AddSubtypes[subtypes=[SHAPESHIFTER]]]]`. `HaveCharacteristics[characteristics, of]` gives the object what another
  object has, each in its layer (rules 613.1d and 613.4b); `LastExiled[cards]` is the card exiled last among cards in
  exile; `AddSubtypes[subtypes]` is "it's still a …" for a subtype, which also makes the effect keep every prior type
  (rule 205.1b). `SetPowerAndToughness` with two `StatOf` and a set of types was refused: the card names three
  characteristics of one card in one phrase. `AddTypes` was refused for "still a Shapeshifter": a `TypeLine` needs a
  card type for a subtype, which the card does not say. The engine implements power with toughness and the creature
  types, and fails explicitly on the other characteristics.
- "Create a token that's a copy of the exiled card" is `CreateTokens[…, token=CopyOf[original=Exiled[]]]`: the token
  of `CreateTokens` is now the sealed `CreatedToken`, a `TokenDefinition` or a `CopyOf[original]` (rules 111.3 and
  707.2). A second effect for copies was refused: the verb is "create" (pattern 1).
- "X is the mana value of that card", after an ability whose cost has {X}, is the effect `XIs[amount]` in the order of
  the text (rule 107.3c): the controller does not choose X, and the engine works it out when the cost is paid and
  again when the ability resolves. Putting the amount where X was, as "where X is" does in an effect, was refused:
  the X is a printed symbol of the cost, and symbols stay symbols. `CostComponent.ForEach` was refused: the card does
  not say "for each".
- "You may copy the exiled card. If you do, you may cast the copy without paying its mana cost." is `May[You[],
  [Copy[objects=Exiled[]], May[You[], [Cast[player=You[], spells=TheCopy[], payment=WITHOUT_MANA_COST]]]]]`.
  `Copy[objects]` creates the copy of a card in the zone of the card (rule 707.12), `TheCopy[]` is "the copy", and
  `Cast[player, spells, payment]` casts while the ability resolves (rule 608.2g) for `SpellPayment.ITS_COSTS` or
  `WITHOUT_MANA_COST` (rule 118.9). One `CastCopy` effect was refused: the card has two verbs and two choices. The
  engine does not copy a spell or an ability on the stack yet (rule 707.10), nor cast a copy of a permanent card, and
  fails explicitly on both. No card reads `ITS_COSTS` yet.
- "Adds one mana of any type that land produced" is the existing `ProducedMana.AnyTypeProducedBy`, which the parser
  now reads after an event that names the land, and which the engine implements: the event of tapping for mana
  remembers the types of mana that were produced (rule 106.12a).

## 2027-01-02: What instructions did, and the last phrases of Mirrodin

These shapes were built before the owner reviewed them, and each one is open to that review.

- "Equip costs you pay cost {1} less" is `Continuous.EquipCostLess[players=You[], mana]` (rules 118.7a, 602.2b and
  702.6a). Giving `CostLess` a second kind of thing was refused: its field is `spells`, and an equip cost belongs to
  an activated ability. Three Modern cards say "… costs you pay cost" (equip, unlock, dash): when the second comes,
  the keyword becomes a sealed value of one element.
- "Each creature you control that's a Soldier or a Knight" is the existing `AllOf` with `AnyOf[OfSubtype, OfSubtype]`:
  "that's a" adds nothing but the subtypes.
- "If that land was nonbasic" is the existing `If[Matches[Subject[0], Not[OfSupertype[BASIC]]], …]`. "Was" is the
  last known information of a permanent that left (rule 608.2h), which `Matches` already uses. "The land's
  controller" is `ControllerOf[Subject[0]]`.
- "If it's an artifact creature, this spell deals 4 damage to it instead" is `If[Matches[it, filter], [DealDamage 4],
  [DealDamage 2]]`, which replaces the sentence before it (rule 608.2c), as "add … instead" already does. The
  sentence before must be one `DealDamage` from the same source to the same object, or the text fails. A replacement
  effect was refused: nothing is replaced, the spell has one instruction that depends on a condition.
- "Target player discards two cards unless they discard an artifact card" is `If[Unless[Pays[player, Cost[Discard[
  Chosen[player, 1, artifact card in that player's hand]]]]], [Discard two], []]` (rule 118.12a).
- "Sacrifice another artifact. If you can't, …" is `If[Unless[MustPay[You[], Cost[Sacrifice[…]]]], effects, []]`.
  Rule 118.12 says that the action is a cost paid on resolution, and that "if you can't" checks whether the player
  started to pay it. `Condition.MustPay[player, cost]` is the sibling of `Pays` for a cost that is not optional; the
  player is not asked. A boolean on `Pays` was refused: prefer an element to a boolean. An `Effect.Sacrifice`
  followed by a condition "nothing was sacrificed" was refused: the rule says that it is a cost. Mana that must be
  paid, and a cost with X, fail explicitly.
- "Exile the top ten cards of your library", as a cost, is `CostComponent.Exile[Top[10, Library[You[]]]]` (rules 118.3
  and 701.13a). It cannot be paid with fewer cards. Any other selection fails explicitly in the engine.
- "You may pay {X}. If you do, … with mana value X or less" is the existing `If[Pays[You[], {X}], …]` and
  `WithStat[MANA_VALUE, AT_MOST, X[]]`. The controller chooses X as the cost is paid (rule 107.3f), and the
  instructions that follow use it. An X that another player would choose fails explicitly.
- "X is …" is one element, `Effect.XIs[amount]`, which stands after the instruction that uses X, as on the card:
  `[CreateTokens[… stats=Creature[power=X[], toughness=X[]]], XIs[amount=Count[…]]]` for "create an X/X … token,
  where X is the number of cards in your hand", and `[CreateTokens[…], XIs[amount=StatOf[MANA_VALUE, Exiled[]]]]`
  for "{X}, {T}: … X is the mana value of that card" (rule 107.3c). The engine reads the definition before it
  follows the instructions that it stands with, and counts it then: for a mode, when that mode is followed. An
  `Effect.WhereX[x, effects]` around the instruction was built for the first wording and merged into `XIs`; the
  printed number `Variable[]` is now `X[]`, as X is everywhere else. A `PrintedNumber` that holds an `Amount` was
  refused: a printed number is what is printed, and the card prints X. Putting the amount on `CreateTokens` was
  refused: "where X is" can define the X of any instruction. An "X/X" token without "where X is" takes the X of its
  spell or ability (rule 107.3a); "where X is" after a token that has no X fails.
- "Whenever equipped creature blocks or becomes blocked by a creature, destroy both creatures" is
  `Destroy[Together[[FromEvent[OBJECT], FromEvent[OTHER_CREATURE]]]]`: both creatures are those of the event, known
  when the ability triggers (rules 603.2 and 608.2h), so moving the Equipment afterwards changes nothing, as the
  ruling says. `Equipped[]` was refused: it is whichever creature the Equipment is attached to when the ability
  resolves. For a block, the object of the event is the creature that the ability is about, on either side.
- "Remove all of them from it and create that many … tokens" is `RemoveCounters[This[], All[], CHARGE]` and
  `CreateTokens[You[], RemovedCounters[], …]`. "Them" are the counters that the condition of the ability names.
  `Amount.RemovedCounters[]` is how many counters the instructions removed (rules 122.1 and 608.2c). Counting the
  counters again was refused: they are gone. `EventAmount` was refused: the event of the ability is the upkeep.
- "Exile them at the beginning of the next end step" refers to the tokens that the sentence before created: the
  instructions have the subject `Created[]`, and the delayed ability says `Move[Subject[0], Exile[]]`, as the
  pattern for what is referred to later says (rules 111.1 and 603.7c). `Selection.Created` is a reference, like
  `Found` and `Sacrificed`.
- "Until end of turn, you gain control of target creature and it gains haste" is one
  `Apply[Modify[Subject[0], [ChangeController[You[]], GainAbility[HASTE]]], UNTIL_END_OF_TURN]`, as for the other
  cards whose sentence makes two modifications of the same objects for the same time. It was two `Apply`.
- "Sacrifice a creature. This spell deals damage equal to that creature's power" is `Effect.Sacrifice` and
  `StatOf[POWER, Sacrificed[]]`. `Sacrificed` was only what a cost sacrificed; it is now also what the instructions
  had a player sacrifice, with its last known information (rule 608.2h). A chosen subject was refused: the creature
  is chosen as the instruction is followed, not before (rule 701.21a).
- "Gains protection from artifacts or from the color of your choice" is `ChooseOne[You[], [[protection from
  artifacts], [ChooseColor[You[]], protection from OfColor[ChosenColor[]]]]]`: a choice is an effect and a reference
  to what was chosen (rules 608.2d and 702.16a). A quality "artifacts or a chosen color" was refused: it would be
  protection from both.
- "If you cast it from your hand" is `Condition.Cast[player=You[], object=This[], from=Hand[You[]]]` (rules 400.7d and
  601.2a). The permanent remembers who cast the spell that it was, and from which zone; a permanent that was put
  onto the battlefield was not cast. A `Happened[SpellCast[…]]` was refused: the event pattern does not say where
  the spell was cast from, and the object is another one now.
- "If that player discards an artifact card this way" is `Happened[Discard[player, artifact], THIS_WAY]`.
  `Period.THIS_WAY` is the time since these instructions began (rules 608.2c and 608.2i). A reference to the
  discarded card was refused: the card says what happened, not which card. Outside instructions that are being
  followed, `THIS_WAY` fails explicitly.
- "Whenever a spell or ability causes a player to shuffle their library" is `CausedBy[Shuffle[EachPlayer[ALL]],
  Any[]]` (rules 701.24a and 701.24e). `EventPattern.Shuffle[player]` is new; `CausedBy` existed, and its cause is
  now any spell or ability, or one that some players control. "That player" is `FromEvent[PLAYER]`. Every shuffle
  that the engine performs today is caused by a spell or an ability, except those of the start of the game.
- "Reveal cards from the top of your library until you reveal a land card" is the `Reveal` that exists, of
  `TopUntil[zone, card]`: the cards from the top down to the first card of the kind, or the whole library when it has
  none (rules 701.20a and 401.1). It is a selection beside `Top[amount, zone]`, so that "exile cards from the top …
  until" can use it too. A `Repeat` of revealing one card was refused: `Revealed[]` would be the last card only, and
  the card has one verb. "A card with that name" is `WithName[ChosenCardName[]]` after "Choose a card name". The
  amount of "until you reveal two land cards" is not in it: no card of the set says it, and it fails.
- After such a revealing, "that card", "the revealed land card" and "the revealed creature card" are
  `LastRevealed[]`: the card that ended the revealing, which is the last card revealed and of the kind that was
  looked for (rules 608.2c and 701.20a). It is nothing when the library had no such card. "The rest" and "all other
  cards revealed this way" are the revealed cards other than it:
  `Every[Objects[Library[…], AllOf[Revealed[], Other[than=LastRevealed[]]]]]`. Before, "that card" was "every card
  of that kind in the library that was revealed", which said "every" and a zone for one card, and "the rest" was
  `In[Library[…], Revealed[]]`, which was only right because the card had already left. "The number of nonland
  cards revealed this way" still counts the revealed cards of a kind. The parser reads "the revealed land card"
  only when a land card is what was looked for.
- "That creature's controller reveals cards from the top of their library until they reveal …. The player puts …
  on the bottom of their library" names the player once, as a subject, `ControllerOf[Subject[0]]`, and the rest says
  `Subject[1]`: it was written seven times.
- "If the revealed land card was a Mountain, this artifact deals double that damage instead" makes an `If` of the
  sentence before it, with `Times[factor=Fixed[2], amount=…]` of its amount, as "add … instead" does for mana (rule
  608.2c). The factor of `Times` is an `Amount`, like every number.
- "The player puts that card onto the battlefield" names who puts it there, so the destination is
  `Battlefield[entering=[UnderControlOf[…]]]` with that player, which rule 110.2a makes true: `Move` has no player
  of its own. Where "the player may put it onto the battlefield", the `May` names the player, and the engine puts
  the card under the control of the player who may.
- "You may have this artifact enter as a copy of any artifact on the battlefield" is
  `Replace[Enters[This[]], May[player, EnterAsCopy[original=Chosen[You[], 1, Objects[BATTLEFIELD, …]]]]]`.
  `EnterAsCopy` stands beside `EnterTapped` and `EnterWithCounters` (rules 614.1c and 707.5), and `Replacement.May`
  says "you may have". A `DoAlso` of an `Apply` of `BecomeCopy` was refused: rule 707.5 says that the permanent does
  not enter and then become a copy, and no duration is stated. The engine gives the entering object the copiable
  values (rule 707.2), so the "enters" abilities of the original work, and lets such an effect be chosen before the
  others (rule 616.1c). `BecomeCopy` stays for an effect that makes a permanent a copy later; no card uses it yet.
- "Its controller chooses target permanent" is a target whose kind is `ChosenBy[chooser, kind]`: the card says who
  chooses, against rule 115.1 (rule 101.1), as the ability is put on the stack (rule 603.3d). A chooser in every
  `Target` was refused: it would print `chooser=You[]` on every target of every card. "Another player controls" is
  `ControlledBy[Except[chooser]]`, and "shares a card type with it" is `SharesWith[CARD_TYPE, …]`.
- "Exchange control of those permanents" is `ExchangeControl[objects]`, of the two permanents (rules 701.12a and
  701.12b). The engine does nothing unless both are on the battlefield under different players, and fails on more
  than two objects. The exchange of life totals (rule 701.12c) will be another effect.
- "Search your library for any number of artifact cards" is `quantity=AnyNumber[]`, and "that many", after cards
  that were found, is `Count[Found[]]`; where no cards were mentioned it stays the number of the event.
- "A creature dealt damage by equipped creature this turn" is the filter `DealtDamageBy[sources, period]` (rules 120.1
  and 608.2i). The source is whatever its description means now: the Equipment may have moved since the damage.
  `Did[event=DealsDamage[…]]` was refused: it reads as if the creature had dealt the damage.
- "With the lowest mana value" is the filter `WithExtreme[extreme=LOWEST, stat, among]`, and `GREATEST` is its other
  value, which "with the greatest power" uses (rules 109.2 and 202.3). `among` is the rest of the description: the
  object is one of those, so "nonland permanent" is said only there. Objects that are tied all match. A `WithStat`
  that compares with an amount `Lowest[…]` was refused as a composition for one word of the card.
- "Destroy target artifact if its mana value is equal to the amount of unspent mana you have" is an `If` around the
  effect, as for "unless" (rule 608.2c), and the amount is `UnspentMana[player]` (rule 106.4).
- "If you had no cards in hand at the beginning of this turn" is `AtBeginningOfTurn[condition]` around the condition
  that was true then (rules 500.1 and 608.2i). "If you had a card in hand", in the next sentence, is an `If` of its
  own, with `AtBeginningOfTurn[Exists[a card in your hand]]`: "had" is about the same moment. It was the `otherwise`
  of the first `If`, which the card does not say. The engine remembers only the number of cards in each hand as the
  turn began, and fails explicitly on any other condition.
- "No cards in hand" and "you control no artifacts" are `Unless[Exists[…]]`, the negation that "can't attack unless
  defending player controls an Island" already has, and "a card in hand" is `Exists[…]`: the card says that
  something is there or not, not how many (pattern 4). `Compare[Count[…], EQUAL, 0]` was replaced on the twelve
  cards of Modern with "control no". The name `Unless` for the word "no" is open to the owner's review.
- "That spell or ability's controller" is `ControllerOf[FromEvent[role=SPELL_OR_ABILITY]]`: the role is new, for what
  an object becomes the target of (rule 115.1). `SOURCE` was refused: it is the source of damage.
- A prevention effect says what happens right after it prevented damage in `then`, which is empty for most:
  `Prevent[damage, amount, uses, then=[GainLife[players=You[], amount=PreventedDamage[]]]]` for "You gain life equal
  to the damage prevented this way" (rule 615.5). A second effect after the `Apply` was refused: the life is gained
  when the damage is prevented, not when the spell resolves. A shield for "the next time" a source would deal damage
  prevents all the damage that the source deals at that time (rule 615.8), and the life is gained once for all of it.
- "The player with the lowest life total" is `WithLifeTotal[extreme=LOWEST, chooserIfTied]` (rules 119.1 and
  608.2d), with the `Extreme` of `WithExtreme`: one word of the cards, one value. The sentence "if two or more
  players are tied for lowest life total, you choose one of them" is the field `chooserIfTied`; without that sentence
  the text fails, because nothing says who would choose. The name of the field is accepted for now. The parser reads
  only "lowest". A `WithLowestLifeTotal` was refused: "highest life total" would need a twin.
- "Each noncreature artifact is an artifact creature with power and toughness each equal to its mana value" is a
  `Modify` of `Each[…]` with `AddTypes` and `SetPowerAndToughness[Each[StatOf[MANA_VALUE, It[]]]]`: "artifact
  creature" keeps the other types (rule 205.1b), and the artifacts that it applied to in layer 4 are the ones whose
  size it sets in layer 7b (rule 613.6).
- "Spend only black mana on X" is the static ability `SpendOnly[mana, on=X[]]` of the spell: see "borrowed
  abilities" below for `on`, which `SpendAsAnyColor` shares.
- An ability on the stack is described like a spell: `ACTIVATED_ABILITY` and `TRIGGERED_ABILITY` are states beside
  `SPELL` (rules 113.3b and 113.3c), and "from an artifact source" is the filter `FromSource[source]` (rule 113.7).
  The parser reads only "activated ability".
- "Distribute three +1/+1 counters among one, two, or three target creatures" is
  `DistributeCounters[total, kind, among]` (rules 122.6 and 601.2d), the sibling of `Damage.Divided`: the division is
  announced with the targets. A `PutCounters` with a divided amount was refused: the card's verb is "distribute".
  "One, two, or three" is the quantity `OneOf[amounts]`, with the numbers of the card; `UpTo` would allow none. The
  engine fails explicitly on numbers that do not follow each other.
- "Each opponent who cast a spell this turn" is the players `Who[did, period]`, the sibling of the filter `Did`
  (rule 608.2i). The event names the players, so they are said once: `SpellCast[spells, player=EachPlayer[OPPONENTS]]`.
  "With the same name as that card" is the existing `SharesWith[NAME, Found[]]` (rule 201.2).

## 2027-01-02: Coins, guesses, skipped steps and extra turns

- "Flip two coins" is `FlipCoins[players, amount]`: the existing `FlipCoins` got the number that the card prints
  (rule 705.1). "If you would flip a coin, instead flip two coins and ignore one" is
  `Replace[CoinFlip[You[]], DoInstead[[FlipCoins[You[], 2], IgnoreCoins[You[], 1]]]]`: `CoinFlip` is the event of
  flipping one coin, and `IgnoreCoins` says how many of the coins that were flipped instead do not count (rules 614.6
  and 705.3). The player knows every coin of the effect before choosing. A field "ignored" in `FlipCoins` was
  refused: "ignore one" is a second verb, and it means nothing outside the replacement, where the engine fails.
  Nothing in the model says whether a flip is called: a flip is one that a player wins or loses unless the
  instructions name a side of the coin (rule 705.2).
- "Flip a coin until you lose a flip or choose to stop flipping" is
  `Repeat[[FlipCoins[You[], 1]], until=AnyOf[[LostFlip[You[]], ChoosesToStop[You[]]]]]`. `Condition.AnyOf` is the
  sibling of `AllOf`; `LostFlip` is true once the player lost a flip of these instructions, and `ChoosesToStop` asks
  the player, as `Pays` does (rule 608.2d). "If you win one or more flips" is `Compare[FlipsWon[You[]], AT_LEAST, 1]`.
  "If you lose a flip, this spell has no effect" is `If[LostFlip[You[]], [HasNoEffect[]]]`: after `HasNoEffect`,
  nothing that is left of the instructions is followed (rules 101.3 and 608.2c). Putting the three later sentences
  in an `otherwise` was refused: the card does not say "otherwise", and the sentence has words of its own.
- "Target opponent guesses whether a card with that name is in your hand" is `Guess[players, whether]`, whose
  condition is what the player says yes or no to, and "your opponent guessed wrong" is
  `Guessed[player, outcome=WRONG]`, with `GuessOutcome` `RIGHT` or `WRONG` (rule 608.2d). A boolean was refused:
  the card prints the word. "If you do and your opponent guessed wrong" keeps `May`, with the `If` inside what the
  player may do. "Reveal your hand" is the existing `Reveal`.
- "That player chooses draw step, main phase, or combat phase" is `ChooseStepOrPhase[player, options]`, a
  `ChooseValue`, and "the chosen step or phase" is `TurnPeriodChoice.ChosenStepOrPhase`, as `ChosenColor` is for a
  colour. `TurnPeriod.MainPhase` is "main phase" without "precombat" or "postcombat": both of them (rule 505.1).
  "Skips each instance of the chosen step or phase this turn" and "skips their next combat phase" are one verb:
  `Skip[players, what]` with `Skipped.EachThisTurn[part]` or `Skipped.Next[part]` replaces `SkipPhase` (rules
  500.11, 614.10 and 614.10a). Two effects were refused: one verb is one element. The engine fails for the untap
  step, the steps of combat, the end step and cleanup, and the beginning and ending phases, which no card skips yet.
- "Each player exiles the top card of their library. The player who exiled the card with the greatest mana value
  takes an extra turn after this one. If two or more players' cards are tied for greatest, the tied players repeat
  this process until the tie is broken." is three instructions in the order of the card (rule 608.2c):
  `Move[Top[1, Library[EachPlayer[ALL]]], Exile[exiling=[By[EachPlayer[ALL]]]]]`,
  `TakeExtraTurn[players=WhoExiled[cards=Every[Objects[EXILE, WithExtreme[GREATEST, MANA_VALUE,
  among=JustExiled[]]]]], after=ThisTurn[]]` (rule 500.7) and `If[Tied[GREATEST, MANA_VALUE, cards=JustExiled[]],
  [Repeat[[Move[Top[1, Library[TiedPlayers[]]], Exile[exiling=[By[TiedPlayers[]]]]]], until=Unless[Tied[…]]]]]`.
- `JustExiled[]` is what the last instruction that exiled cards exiled; it is a reference, so it stands in
  `among` without a wrapper. `WithExtreme` keeps the cards that are tied for greatest, and `WhoExiled` names the
  players who exiled them. `Condition.Tied[extreme, stat, cards]` says "two or more … are tied for greatest" in the
  words of the card, and "until the tie is broken" is its `Unless`; it replaced `Compare[Count[…], AT_LEAST, 2]` of
  the long selection, which was written four times and is now written once. `TiedPlayers[]` is "the tied players":
  the players who exiled the cards that `Tied` last found tied, so only the players of the last tie go on, as the
  ruling says. A subject was refused for them: a subject is fixed at its first use, and the tied players change
  with every repetition.
- The engine follows the sentence about the tie before the instruction that it stands after, because nobody is "the
  player who exiled the card with the greatest mana value" while players are tied: the model keeps the order of the
  card, and the engine does the work. The model had the extra turn last.
- A player whose library is empty exiles nothing (rules 101.3 and 609.3), is not among the players who exiled a
  card, and cannot take the turn, as the ruling says: "If a player fails to exile a card, they can't take the extra
  turn." `JustExiled[]` holds only the cards of the last time, so the others are compared without that player, and a
  tied player who fails in a repetition drops out: the greatest card of those who did exile wins, even a land, or
  those players are tied again and go on. If none of the tied players can exile a card, the process stops, because
  repeating it is impossible and would never end; nobody exiled a card that time, so nobody is "the player who
  exiled the card with the greatest mana value" and nobody takes the turn. The tie gives no turn to the players who
  were tied before. One resolution gives one extra turn at most: the turn is only given once no cards are tied.
- The existing `Exiled` was refused: it keeps every card that the source exiled, and only the cards of the last time
  are compared. An element for the whole process was refused: each sentence has its own. A `Selection.Greatest` was
  built first and removed for `WithExtreme`. `Who[did, THIS_WAY]` was refused for "the player who exiled": no event
  says who exiled a card, and "this way" is everything that the ability did, not the last time of a process that is
  repeated.

## 2027-01-02: Chance is given to a game, and a card test fixes its coins

Everything random in a game comes from a `Chance` that the state of the game receives when it is created: a seed for a
real game (`Chance.seeded`), as before. A coin is flipped with `GameState.flip()`, which asks the chance for the side
of that flip, by its number. A chance keeps nothing of the game, so a return to a snapshot gives the same coins again.
The card tests give their games a chance whose coins land as `Scenario.coins("heads", "tails")` says; a flip more
than that fails, and so does a coin that was fixed and never flipped. Nothing about tests is in the state of a game,
and nothing is kept in a singleton.

Three rulings of the engine from the card tests of Mirrodin:

- A token that left the battlefield lies in its new zone until state-based actions are checked (rule 111.7), and it
  can't move from there (rule 111.8). It is not a card (rule 108.2b): "the top cards of a library", "reveal cards
  until" and "a creature card in a graveyard" (rule 109.2a) do not see it, and it is not drawn.
- A player is not asked "you may" about something impossible (rule 608.2d): entering as a copy without anything to
  copy, casting a copy or a card that does not exist, and copying something that does not exist. So "you may copy
  the exiled card" without an exiled card asks nothing (Isochron Scepter), and neither does "you may copy the other"
  when only one card was exiled (Spellweaver Helix). This is one rule for the three cases: the Scepter was first
  asked and copied nothing, which was not consistent with the other two.
- "You may cast the copy" after several copies were made gives a choice for each copy (rule 707.12a). One question
  can't say that, so the engine fails explicitly when there is more than one copy.
- A copy of a card that lies in a hand, a library, a graveyard or exile until it ceases to exist is not a card
  (rules 108.2 and 707.10a), like a token that left the battlefield: what is said of the cards of a zone is not said
  of it. Neither is discarded, by an effect or in the cleanup step (rules 108.2b and 402.2).
- The mana of a total cost is one payment: the cost of a spell with its additional costs, such as an entwine cost
  (rules 601.2f and 601.2h), the costs of several effects to attack or to block (rules 508.1h to 508.1j and 509.1d to
  509.1f), and a cost that is paid while something resolves (rule 118.3). Paid one after the other, the first could
  take the mana that only the second can use, and the player would be asked to order them.
- The coins of an effect that lie on the table until the effect has its results are in the state of the game, so a
  return to an earlier state takes them back (rule 734.1). They were kept outside it.

## 2027-01-02: Controlling another player

- "You control target player during that player's next turn" is
  `ControlPlayer[controller=You[], players=Subject[index=0], during=NextTurnOf[player=Subject[index=0]]]` (rules
  724.1 and 724.1b). A turn that a card names is a `TurnReference`: `ThisTurn[]` for "after this one", and
  `NextTurnOf[player]`, which names its player, in the family of `DuringNext` and `Skipped.Next`. It is the next turn
  that the player actually takes. A constant `THEIR_NEXT_TURN` was built first and replaced: a pronoun in a name does
  not say whose turn it is. `Condition.DuringNext` was refused: it names a step or phase, and the effect is not a
  condition. An `Apply` of a continuous effect was refused: the effect has no duration of rule 611.2, and nothing in
  the layers. The engine fails explicitly on an extra turn after the next turn of a player, on control during "this
  turn" or during the turn of somebody else than the controlled player, which rule 724.1 does not know, and on
  several controllers for one player.
- The engine and `Decisions` keep naming the player whom the rules allow or tell to decide, and one place says who
  makes that decision: `GameState.decider`, which `Game.decider` shows (rules 724.5, 724.8 and 724.9). So the
  decisions of a controlled player are paid with that player's own resources (rule 724.5a), that player is still the
  active player and has priority (rule 724.3), and conceding, which is not asked through `Decisions`, stays with the
  player (rule 724.6). Passing the controller as the player of each question was refused: a question would no longer
  say whose decision it is, and the controller also decides for themselves. `Game.canSee` shows a controller what the
  controlled player can see (rule 724.4); the engine has no cards outside the game. The effect waits in the state for
  the beginning of a turn of the player, where the last one created replaced the others (rule 724.1a), it ends when
  the next turn begins, and it ends when the controller leaves the game (rule 800.4a).
- In a card test, `by(ALICE, answer)` is an answer that Alice gives, also for a player whom she controls, and
  `by(ALICE, BOB, answer)` is one that she gives for Bob. An answer `by(BOB, …)` is not used while Alice controls Bob.

## 2027-01-02: Cards exiled face down and played from exile

- "Exiles the top card … face down" is `Move[…, destination=Exile[exiling=[FaceDown[]]]]`: `Exile` got the list
  `exiling` of what the card adds to the rules, as `Battlefield` has `entering`, and it is empty for a card that is
  exiled face up (rule 406.3). A value `facing=FACE_UP` on every exile was refused, and so was a destination
  `ExileFaceDown`, a name with a suffix.
- Who exiles is `Exiling.By[player]` in the same list, wherever the card names the player: "that player exiles the
  top card of …" (Shared Fate), "target player exiles a card from their graveyard" (Scrabbling Claws, Merrow
  Bonegnawer) and "each player exiles the top card of their library" (Timesifter). `Move` has no player of its own,
  as "the player puts that card onto the battlefield" is `UnderControlOf`, and later words refer to the cards that
  the player exiled (rules 406.2 and 701.13a). Of several players who are named, each exiles the card that they
  own; the engine fails when they would exile the card of somebody else. Where the card names nobody ("Exile target
  card"), the controller of the spell or ability exiles. `WhoExiled` and `ExiledBy` rely on this: the engine no
  longer infers that the top card of a library is exiled by the player whose library it is, which the four cards of
  Modern with "exiles" now all say themselves.
- "The top card of one of their opponents' libraries" is
  `Chosen[chooser=FromEvent[PLAYER], 1, Top[1, Library[OpponentsOf[FromEvent[PLAYER]]]]]`: the player chooses one of
  the top cards of the opponents' libraries, so an empty library is not a choice (rule 608.2d), and nothing happens
  when every one is empty (rule 614.6). A new choice of a player, `ChosenPlayer[chooser, among]`, was refused: the
  existing `Chosen` says it. `OpponentsOf[players]` is new, beside `ControllerOf` and `OwnerOf` (rules 102.2 and
  102.3): `EachPlayer[OPPONENTS]` is only the opponents of "you". `Except[that player]` was refused as a paraphrase.
- "Each player may look at cards they exiled with this enchantment" is
  `MayLookAt[players=EachPlayer[ALL], cards=Every[Objects[EXILE, AllOf[ExiledBy[CurrentPlayer[]], ExiledWith[This[]]]]]]`
  (rules 406.3 and 701.20e). `ExiledBy[players]` is a new filter for "they exiled", and `CurrentPlayer[]` is the one
  player, of each, that the words are applied to, as in instructions (rule 608.2f). A field `by` in `ExiledWith` was
  refused: it would have no value for the cards that say nobody. "You may look at the cards exiled with this
  enchantment" is `MayLookAt[You[], ExiledWith[This[]]]`.
- "They may play lands and cast spells from among those cards" is `MayPlay[players, cards]`, with the same cards again:
  a static ability has no subjects to refer back to. To play lands and cast spells from among cards is to play those
  cards (rule 701.18b), so the model has one element and no list of what may be played; "cast creature spells from"
  will be a filter in the cards. The parser reads "they" only after "each player", and "you" only after "you".
- The engine keeps, on the card in exile, that it is face down, who exiled it and who was ever allowed to look at it
  (rules 110.5d and 406.3): the object that it becomes elsewhere knows nothing of it (rule 400.7). A face-down card
  has no characteristics (rule 406.3a); whoever plays it must be able to look at it (rules 406.3b and 601.3f), and it
  is turned face up just before it is played (rule 406.3a), which is how the engine knows what it can be played as.
  A card is played from exile when lands and spells are played from a hand (rules 305.1, 305.2 and 117.1a). The
  engine fails explicitly when an effect puts a face-down card of exile onto the battlefield or the stack otherwise.
- The card tests got `castFromExile`, `playFromExile` and `canSeeInExile`, and a face-down card has its printed name
  in a test, which knows every card.

## 2027-01-02: Flood counters, a single graveyard, the other card and borrowed abilities

- "That player puts a flood counter on target non-Island land they control of their choice" is a target whose kind
  is the existing `ChosenBy[chooser=FromEvent[PLAYER], kind]`: "of their choice", after a target, names the player
  of the sentence as the one who chooses it (rules 101.1 and 603.3d). "They control" is
  `ControlledBy[FromEvent[PLAYER]]`, and "non-Island" is `Not[OfSubtype[ISLAND]]`. Nothing was added.
- "That land is an Island for as long as it has a flood counter on it" is the existing
  `Apply[Modify[Subject[0], [SetBasicLandTypes[ISLAND]]], AsLongAs[Matches[Subject[0], WithCounter[FLOOD]]]]`: rule
  305.7 makes "is an Island" the setting of the land type, as "are Islands" already was, and rule 611.2b gives the
  duration. Nothing was added.
- "If all lands on the battlefield are Islands" is `Condition.AllMatch[objects, filter]`, the sibling of `Exists`
  (rules 109.2 and 608.2h); it is true of no objects. `Matches[Every[…], filter]` was refused: `Matches` is true when
  one object matches. `Unless[Exists[a land that is not an Island]]` was refused as a paraphrase. "Them", after the
  condition, is `Every[…]` of the same lands: the condition is outside the instructions, so it can't be a subject.
- "Two target sorcery cards from a single graveyard" is
  `Target[2, InSingleZone[objects=Objects[GRAVEYARD, OfType[SORCERY]]]]`: the targets of one "target" are in the same
  zone of the same player (rules 115.1, 400.1 and 601.2c). It wraps the description as `ChosenBy` does. A zone of its
  own, such as a graveyard of "one player", was refused: the zone does not say that the targets are chosen
  together. The engine asks for the first target among the cards that have enough others in their graveyard, and for
  the others among those. The parser reads the words only for targets: "put two cards from a single graveyard", a
  cost of later sets, fails.
- "Whenever a player casts a card" is `SpellCast[spells=CARD, …]`: `CARD` is a state beside `TOKEN` and `SPELL`, for
  a spell that is a card and not a copy (rules 108.2, 108.2b and 707.10). `Not[TOKEN]` was refused: a copy of a card
  is not a token.
- "If it has the same name as one of the cards exiled with this artifact, you may copy the other" is the condition
  `Matches[FromEvent[OBJECT], SharesWith[NAME, ExiledWith[This[]]]]`, a subject
  `Chosen[You[], 1, Objects[EXILE, AllOf[ExiledWith[This[]], SharesWith[NAME, FromEvent[OBJECT]]]]]` for "one of the
  cards", and `Copy[Every[Objects[EXILE, AllOf[ExiledWith[This[]], Other[than=Subject[0]]]]]]` for "the other"
  (rules 201.2a, 607.2a and 607.3). The one card is a subject so that it stays the same card; when both exiled cards
  have the name, the controller chooses which is the one, and the other is copied once, as the ruling says. Without
  the subject, "the cards that do not have the name" would copy nothing then. Nothing was added to the model.
- "Gains all activated abilities of target creature until end of turn" is the modification
  `GainActivatedAbilities[of]` in layer 6 (rules 113.3b and 613.1f). As the effect of a resolved ability, it gives
  the abilities that the creature has then (rule 611.2c), also those that a keyword stands for. The abilities of
  the model say `This[]`, which is why the reminder text about the name needs nothing (rule 201.5). A `GainAbility`
  with a sealed "what" was refused for now: it would change the model of every card that grants a keyword. "Except
  mana abilities", which later sets print, will be a value of it.
- "You may spend blue mana as though it were mana of any color to pay the activation costs of this creature's
  abilities" is `SpendAsAnyColor[players, mana=[BLUE], on=ActivationCosts[sources=This[]]]` (rules 602.1a, 602.1e
  and 609.4b), and "spend only black mana on X" is `SpendOnly[mana=[BLACK], on=X[]]` (rules 107.3a and 601.2h). `on`
  has one type for both: `ManaUse`, what the mana is spent on, with the values `X[]` and `ActivationCosts[sources]`;
  casting spells will be another value of it. `SpendOnly` first took the `X` of the amounts, which is a number and
  not a use of mana: the two were merged. The engine fails explicitly on "spend only" for activation costs, on "as
  any color" for X, and when an effect changes the cost of a spell that says "spend only … on X", because the changed
  cost no longer shows its X. Colorless is not a color, so blue mana does not pay for {C}. "Mana of any type" is
  another effect, which fails.

## 2027-01-02: Exile is an effect of its own

- "Exile" is a keyword action: "To exile an object, move it to the exile zone from wherever it is" (rule 701.13a, and
  rule 406.2). It is the effect `Exile[objects, exiling]`, as `Destroy`, `Discard`, `Sacrifice` and `Mill` are: "Exile
  target creature." is `Exile[objects=Subject[index=0], exiling=[]]`, where it was
  `Move[objects=Subject[index=0], destination=Exile[exiling=[]]]`, a composition for a word that the rules have
  (pattern 4). About 145 instructions of the Modern cards that parse changed, 21 of them in Mirrodin.
- `exiling` keeps its meaning and its values: `FaceDown[]`, and `By[player]` where the card names who exiles. "That
  player exiles the top card … face down" (Shared Fate) is `Exile[objects=…, exiling=[By[…], FaceDown[]]]`. A field
  `player` was refused: most cards name nobody, and the list is empty when the card adds nothing (pattern 5).
- The destination `Exile` is removed: no card of Modern that parses puts something "into exile" with other words
  than the verb. `Move` keeps the destinations that a card names: a hand, a graveyard, the top or the bottom of a
  library, and the battlefield.
- "Exile it instead of putting it into its owner's graveyard" is
  `Replace[event=Countered[objects=Subject[index=0]], replacement=DoInstead[effects=[Exile[objects=Subject[index=0],
  exiling=[]]]], uses=ONCE]`: the same effect, in the replacement that "instead" already has for draws and coins
  (rules 614.1a and 614.6). The replacement `MoveTo[zone]` is removed: the five cards with these words were its only
  use. The engine turns the event into the exiling of its object, which must be what the effect names, and fails
  explicitly on other instructions instead of such an event.
- One handler exiles, through `Performer`: it remembers the cards as `Exiled`, `JustExiled` and `ExiledWith`, and who
  exiled them, as it did for `Move`.

## 2027-01-02: a faster build that checks as much

Measured on four cores, while another job used them too, so the numbers are medians of noisy runs.

- **Every Maven run of `./mtg` reaches `package`.** The compiler plugin remembers the paths of the dependencies, and
  compiles a module again when they change. A dependency in the reactor is `target/classes` before `package` and the
  jar after it, so a quick command (`process-classes`) after a build, or a build after a quick command, compiled
  every module again: 45 s and 110 s for nothing. The quick commands now run `package` without the tests, in 5 s
  when nothing changed, and `./mtg test` and `./mtg repo check` run `package` too. The tests that a change concerns
  are still compiled by the next build: the plugin also remembers the size and the date of every dependency.
- **`./mtg compile` is the profile `fast`, in `target/fast`.** The parent's `-Pfast` compiles without Error Prone and
  NullAway, which take half of the compilation time. Its classes must never be up to date for a build, see "quick
  commands compile with Error Prone", so the profile of this project gives them their own directory. It also
  compiles the tests, which the parent's does not, and skips Spotless and the enforcer.
- **`--threads 1C`.** Maven builds the modules that do not depend on each other at the same time. No plugin of the
  build warns that it is not thread-safe. The lines of several modules are mixed in the log, which the launcher
  only reads line by line, except for the message of a failed test, which Surefire writes in one piece.
- **The test classes of `mtg-engine` and `mtg-engine-tests` run in parallel**, and the tests of a class one after the
  other. They share nothing that changes: each test creates its game, the cards parsed for the tests are in a
  concurrent map, and the results of the card tests are written under a lock. The other modules have few tests,
  which take less time than their start, and stay sequential.
- **The JVM of Maven stops at the first compiler before a command**, with `-XX:TieredStopAtLevel=1`: that run usually
  finds nothing to compile, and then takes a fifth less time and half the processor time. A build does not use it:
  Checkstyle and Spotless run in that JVM, and a clean `validate` took a third more time with it.
- **Not done.** Compiling inside the Maven process instead of a new one for each module uses a third less processor
  time, but the arguments of Error Prone would have to be copied from the parent, and a copy can drift from the
  checks of the parent. `-XX:TieredStopAtLevel=1` for the compiler uses less processor time and more time on the
  clock. The build cache extension of Maven would skip the tests of the modules that did not change, and the build
  runs every test.

## 2027-01-02: a print is a card of Scryfall in one finish

The owner asked for the rarity of a card in a print table, in which a card is several times, as the basic lands are.

- **A print is one physical version of a card**: a set, a collector number and a finish. The table `print` has one
  row for each, with the rarity, whether it is found in boosters, the colour of the border, and the name and the type
  line of the card, so that a basic land is told without its oracle text. Only English prints are stored, as for the
  cards.
- **Its identity is `PrintId`: the identifier of Scryfall and the finish**, stored as `<uuid>:<finish>`. Scryfall gives
  one identifier to a card of a set with a number. In Eighth Edition the foil is a card of its own (`12★`, black
  border), but from Mirrodin on one card of Scryfall has the finishes `nonfoil` and `foil`: the finish must be a part
  of the identity. It is never a number that the database counts, because a sync builds the database again and the
  inventory of a player refers to the print.
- **A print is never removed**: one that Scryfall no longer has stays with `is_current = 0`, is found by its
  identifier, and is in no list. The table `printing`, which says that a card is in a set, stays as it was.
- **Version 4 of the tables.** The upgrade creates the table and empties `source`, so that the sync reads the prints
  from the bulk file that is already downloaded.
- **No legality in the prints.** `CardDatabase.prints` leaves nothing out for Modern: a booster holds what was printed.
  Scope stays a matter of the queries that list cards.
- **Tests read the prints of a set from a fixture**, one line for each print in `fixtures/prints/<set>.jsonl`, which
  `./mtg db fixtures -s <set>` writes together with the cards. `PrintSource` gives the prints to what needs them: the
  database outside tests (`DatabasePrints`), the fixtures in tests.

## 2027-01-02: print sheets, runs and collations

`mtg-products` knows how the cards of a set are printed and put into packs. It depends on the card data only.

What the sources say, and which they are:

- **The Collation Project** (https://www.lethe.xyz/mtg/collation/, read on 2027-01-02: the overview, sequential
  collation, striped collation, Sixth Edition, Onslaught) rebuilt the sheets of many sets from the order of the cards
  in packs. Cards are printed on sheets, 10 × 11 cards in those years. With **sequential collation**, which the
  printings of the USA use, a pack holds cards that follow each other on the sheet, each row from left to right, the
  rows from top to bottom, and the first card again after the last. What is known is therefore a **run**, the order
  of a sheet or of a part of it, rather than the drawing of the sheet. A card is usually several times in a run, far
  enough apart that a pack cannot hold it twice, and in one run only. Belgian printings use striped collation, which
  is not implemented: no booster needs it yet.
- **mtg.wtf** publishes the data of its sealed simulator (github.com/taw/magic-sealed-data, `sealed_basic_data.json`).
  It is statistical: which prints are on which sheet and how often, and the chances of the foils, without any order.

The model:

- **`PrintSheet` is either `Sequenced`**, a list of `PrintRun`s whose order is known, **or `Unordered`**, of which only
  the content is known: the prints and how many times each. Both say what is on them as a multiset.
- **A pack takes cards** (`Take`) from a run or from an unordered sheet. From a run, they are the cards that follow
  each other from where the pack before it stopped; the first pack of a box starts at a place chosen at random, each
  place with the same chance. From an unordered sheet they are different cards, each with the chance of its copies.
- **A `BoosterProduct` is data**: the sheets, the parts of the pack in order (`PackSlot`), for each part the ways to
  fill it with their weights (`PackVariant`: packs are cut one after the other from runs of different lengths, so
  the number of cards from each run changes from pack to pack), and the foils. Chances are integers and fractions
  (`IntFraction` of gaia), never floating-point numbers.
- **`BoosterOpener` cuts a box, or one pack, with the `RandomGenerator` that it is given**, and keeps nothing: the
  same generator gives the same box. Nothing uses a static source of chance. The entry about display boxes says what
  a box is.
- **A booster is defined by a TOML file** of the module, named after its code and listed in `BoosterCatalog`, and is
  built from the prints of its set. A set whose runs are known needs a file, and no code.

## 2027-01-02: the booster of Eighth Edition

The rules of the owner, given on 2027-01-02, come first:

1. "No duplicates in a single pack." Among the cards of a pack that are not foils, no card is twice, the basic land
   included.
2. "There may be a foil per booster, and that one *could* be a duplicate of a non foil card." At most one foil in a
   pack. It may be the same card as another card of the pack.
3. "For the booster distribution, find another set with the same number of cards and rares." That set is Onslaught
   (2002): 110 commons, 110 uncommons, 110 rares and 20 basic lands, as Eighth Edition (2003).

**Known exactly**, from the card data of Scryfall: the 350 cards of the boosters, which are 110 commons, 110
uncommons, 110 rares and four versions of each of the five basic lands, all with a white border; the 350 foils, which
are prints of their own with a black border and a star after the number; the seven cards of the fixed decks (`S1` to
`S7`) and the foil `S5a`, which are in no booster. From the product: 15 cards, of which 10 commons, 3 uncommons, 1 rare
and 1 basic land.

**Not published, and not rebuilt by anyone**: the sheets. The Collation Project has no page for Eighth Edition,
Seventh Edition or Mirrodin. Other sources, as reported by a web search and not read: the MTG Wiki, "Print sheet"
(https://mtg.wiki/page/Print_sheet), gives four sheets of 110 cards, which are the rares, the uncommons, the commons
and the basic lands, of which ten prints are five times on the sheet and ten six times, and says that the seven
other cards were only on the sheets of the fixed decks and that Seventh Edition brought the basic lands back into
boosters; The Magic Librarities (magiclibrarities.net) lists an uncut test sheet of Eighth Edition by PBM Graphics, in
the USA, dated 29 November 2002, which fits sequential collation.

**The runs are those of Onslaught** (https://www.lethe.xyz/mtg/collation/ons.html), of the printing of the USA:

| Run | Slots | Cards | A pack of Onslaught takes |
|---|---|---|---|
| common AC | 110 | 55, each twice | 5 or 6 |
| common B | 60 | 30, each twice | 3 |
| common D | 50 | 25, each twice | 2 or 3 |
| uncommon A | 110 | 55, each twice | 1 or 2 |
| uncommon B | 110 | 55, each twice | 2 or 1 |
| rare A | 60 | 60, each once | 1, or none |
| rare B | 50 | 50, each once | none, or 1 |

The runs B and D are probably one sheet, and the two rare runs too. The copies of a card are at least 10 slots apart,
so a pack cannot hold a card twice. The wiki's single sheet with each common once disagrees with two sheets that have
each common twice. The owner asked for Onslaught as the template, so the runs stay; every common has the same share
of the packs either way.

**Which card of Eighth Edition is where is an estimate.** The procedure is `SheetTemplate`, in the tests of
`mtg-products`; `EighthEditionLayoutTest` runs it again and compares the result with `8ed.toml`:

1. The runs of Onslaught are in `onslaught-runs.toml`, with the colour of each card. In the common runs and in the
   uncommon run B the colours follow each other as black, white, red, blue, green, without an exception; the
   uncommon run A adds a land after every ten cards; the rare runs mix the colours with less order.
2. A card of Eighth Edition takes the place of a card of Onslaught of its group: one of the five colours, or the
   others, which are the artifacts and the lands. The cards of the set go in the order of their collector numbers,
   those of Onslaught in the order of the runs and of their first slot. A card is therefore as many times in a run as
   the card of Onslaught, and as far from its other copy.
3. The two sets do not have as many cards of each group:

   | | Each colour | Artifacts and lands |
   |---|---|---|
   | Commons of Onslaught | 21 | 5 |
   | Commons of Eighth Edition | 22 | 0 |
   | Uncommons of Onslaught | 21 | 5 |
   | Uncommons of Eighth Edition | 18 | 20 |
   | Rares of Onslaught | 19 | 15 |
   | Rares of Eighth Edition | 18 | 20 |

   The five common lands of Onslaught are the cycling lands, all in the run D, each in the slots of its own colour
   in the cycle: a card of that colour takes their place, and the common runs of Eighth Edition follow the cycle
   without an exception. Three uncommons and one rare of each colour give their place to an artifact or a land.
   They are spread over the runs: of the `k` cards of the `i`-th colour (white, blue, black, red, green, from 0), of
   which `e` are too many, the cards `(5j + i) * k / (5e)` for `j` from 0, rounded down.

**What a pack takes is adapted, and is an estimate too.** Onslaught has 11 commons in a pack and no basic land, Eighth
Edition 10 commons and a basic land.

- The two sheets of commons have 110 slots each and are printed as often, so they are used up at the same speed: a
  pack of Onslaught takes 5.5 cards from each (5 or 6 from AC; 3 from B and 2 or 3 from D, that is 6 to 5, as their 60
  and 50 slots). With 10 commons, a pack takes 5 from each sheet: always 5 from AC, and from B and D 3 + 2 in 8 packs
  of 11 and 2 + 3 in the others, again 6 to 5. Every common is then in one pack of eleven, which is what one sheet
  with each common once gives too. The page of Onslaught says that a foil basic land takes the place of an AC card,
  which suggests that the land of Eighth Edition took a whole AC card; that would make 55 commons a fifth rarer than
  the 55 others, so it was not followed.
- The three uncommons are one from a run and two from the other, half of the packs each way, as in Onslaught.
- The rare comes from the run A in 6 packs of 11 and from B in the others, as their 60 and 50 slots, so that every
  rare has the same share. The page does not give this ratio.
- The basic land is one of the 20 prints, each with the same share, from an unordered sheet: neither the order of
  that sheet nor which ten prints are six times on it is known, and a guess would favour ten prints without a
  reason. `PrintSheet.Unordered` holds a number of copies for each print, for the day it is known.

**The foils.** Onslaught advertised one foil for 70 cards, and mtg.wtf uses the same for Eighth Edition, with foils of
each kind that are independent of each other. The rule of the owner allows one foil at most, so: a pack has a foil
with the chance 15/70 = 3/14, which keeps one foil for 70 cards; the foil is a common, an uncommon, a rare or a basic
land as 10 : 3 : 1 : 1, the cards of a pack with its land; it is any foil of its kind with the same chance, from an
unordered sheet, as the order of the foil sheets is not known. It takes the place of a card of its kind, as in
Onslaught: the last common, which is a B or D card; one of the two uncommons of the same run; the rare; the basic
land. That a foil basic land takes the place of the basic land follows the rule of the owner, since in Onslaught it
took the place of a common.

**The order of the pack**: the commons (AC, B, D), the uncommons, the rare, the basic land, and the foil last. The page
of Onslaught gives commons, uncommons, the rare last, and a foil at the end. No source says where the basic land of
Eighth Edition was: after the rare is a choice.

**No duplicate** holds by the runs: the copies of a card are further apart than what a pack takes, each card is in one
run only, and one basic land is taken. `BoosterOpener` still checks every pack, and cuts the whole box again if a
card is twice in a pack, so that the boxes without a repeated card keep their shares; for Eighth Edition that never
happens, and a test proves it for every place of every run.

## 2027-01-02: the collections of the players are a file of their own

- **A collection is the unopened boosters of a player and an inventory**, which is a multiset of `PrintId`s
  (`Multiset` of gaia): how many copies of each print. `mtg-collection` holds it, on top of `mtg-products`.
- **Opening is one transaction.** It removes the booster and adds its cards to the inventory: if anything fails, the
  booster is still unopened and the inventory unchanged. The transaction takes the right to write at once, so that
  two programs cannot open the same booster. At first the cards of a booster were decided when it was opened; the
  entry about display boxes replaced that.
- **The file is `.mtg/collection/collection.db`**, in SQLite, beside the other local data and shared by the worktrees.
  It is not in the card database, which a sync replaces. Its version is in `user_version`; a file of an older
  version that the code knows is upgraded in place, in the transaction that first uses it, and a file of any other
  version is refused. `CollectionStore` takes the path, so that tests use a temporary directory.
- **There is a collection for each player**, by a `PlayerId`. The commands use the player `player` unless `--player`
  names another. Nothing about a player is kept in memory: `PlayerCollections` and `CollectionStore` hold no state.
- **A booster is free for now**: the owner asked for "just a button".

## 2027-01-02: display boxes, and one supply for all players

The owner, on why the sheets matter: "It's so that boosters don't have repetitions in their rare distributions, and
booster are usable for draft play". A booster cut from its own random place of every run does not give that: two
boosters can hold the same rare. Real packs of one box are cut one after the other. The owner decided: "One shared
box", and then "Yes, shuffle the order of the packs".

- **A display box** (`BoosterBox`) is a number of packs of one product that are cut one after the other. The number
  is data of the product (`box-size`): 36 for Eighth Edition, as The Collation Project says of those years ("Booster
  boxes have 36 packs", on its pages of Onslaught and Sixth Edition). `BoosterOpener.box` starts at a place chosen at
  random on each run, and each pack continues on each run where the pack before it stopped, going back to the first
  card after the last. The 36 packs of a box of Eighth Edition therefore hold 36 rares that follow each other on the
  two rare runs of 60 and 50, so no rare is twice in a box, and a draft table of eight players with three packs each
  has no rare twice. The other runs are shorter than what a box takes (180 cards of the 110 of the run AC), so a box
  holds a common three or four times, as a real box does.
- **What stays a matter of each pack**: which way each part is filled (3 + 2 or 2 + 3 commons of the runs B and D,
  1 + 2 or 2 + 1 uncommons), and the foil (at most one, 3/14, a kind by 10 : 3 : 1 : 1, any foil of its sheet, which
  may be a card of the pack or of another pack).
- **The order in which the packs leave the box is chosen at random** when the box is cut, each order with the same
  chance, and is a part of the box (`BoosterBox.order`, `handedOut`). The cards of a run are never shuffled; only the
  packs are. The reason: the runs are public in this repository, so with packs handed out in the order of the cut,
  a player who opened a booster would know the rare of the next one. Now a booster says nothing about the next,
  except that it is another pack of the same box. No source says how the packs were put into a real box, so this
  order is a choice.
- **Estimates.** No source says how the two rare runs alternate inside a box: each pack takes the next card of the
  run A with the weight 6 and of the run B with the weight 5, as before, so that every rare keeps the same share. The
  same holds for the two ways of the commons and of the uncommons. That a foil rare or a foil basic land takes the
  place of the normal one without using a card of the run is kept from the pack alone. The basic land sheet has no
  known order: a box uses every copy of the sheet once, in an order chosen at random, before one comes again, which
  is what a sheet cut into packs gives whatever its order (36 packs use the 20 prints once and 16 of them twice).
  The foil sheets are not treated that way: a foil is rare enough that a box says nothing about their order.
- **One supply for all players.** `PlayerCollections.acquire` gives the next pack of the current box of the product;
  when the box has no pack left, a new box is cut. Players who acquire one after the other get different packs of
  the same box, which is what makes a draft table work. Finding the box, cutting a new one if needed, counting the
  pack as taken and giving it to the player are one transaction that takes the right to write at once: two programs
  never get the same pack. `./mtg booster box <booster>` shows the box and how many boosters are left, and nothing
  about their order.
- **The cards of a pack are fixed when its box is cut, and stored then**: the store keeps the prints of every pack of
  a box, in the order in which the packs leave it, and a booster is a place in that order (`BoxPlace`). They are only
  shown when the booster is opened: nothing of `PlayerCollections` gives them before. Opening reads them, whoever
  opens and whenever, in any order, and cannot roll again. Storing the cards was preferred to storing a seed or the
  places on the runs, which would give other cards as soon as a run or the code that cuts changes: a sealed pack
  keeps its cards. So when `8ed.toml` changes, the packs of the boxes that exist keep the cards of the layout they
  were cut from, the unopened ones and those still in the box, and the next box follows the new layout. Opening
  looks each print up on the sheets of the product; if the product no longer has one, opening fails with a message
  that names the print, and the booster stays unopened with its cards.
- **Storage**: version 2 of the file adds `box` (product, packs, taken), `pack_card` (box, place, position, print)
  and the box and place of a `booster`. A file of version 1 gets the tables and the columns when it is first used.
  Its unopened boosters have no box (`UnopenedBooster.place` is empty) and open as before: their cards are decided
  when they are opened, as a pack taken at random from the production (`BoosterOpener.open`). They are not put into
  a box, since a box is 36 packs cut together.

## 2027-01-02: the repository checks are built after the card tests

`RepositoryTest` reads the results that the card tests of `mtg-engine-tests` record during the same run. Since the
modules that do not depend on each other are built at the same time, `mtg-repo` started before those tests had
finished, and found cards without a result. `mtg-repo` now depends on `mtg-engine-tests`, only for the order.

## 2027-01-02: the first window is JavaFX over a screen that is tested without it

The owner asked for a first GUI: a button to get a booster, and opening a booster puts its cards in the inventory.
They chose JavaFX.

- **`mtg-gui` holds it, and JavaFX stays thin.** `CollectionScreen` is what the window shows and does, without any
  type of JavaFX: its actions (`refresh`, `acquire`, `open`) call `PlayerCollections`, `BoosterCatalog` and
  `PrintSource` and return a `ScreenState`, a record with the kinds of booster, the unopened boosters, the last
  opened pack, the lines of the inventory and a problem in plain words. It never throws: a missing card database
  says to run `./mtg db sync`. Its tests use the prints of the fixtures, a temporary collection and a seeded chance.
  `CollectionWindow` only shows a state and calls an action; `Gui` opens the window.
- **The screen keeps no collection.** The boosters and the inventory stay in the file of the collections; the screen
  of a window only remembers what it shows, and each window has its own. Nothing of a player is in a singleton.
- **The storage is not called on the thread of JavaFX**: each window has one background thread for its actions, and
  the buttons are disabled until the state comes back.
- **It starts with `./mtg gui [--player <name>]`**, a command of `mtg-cli` wired with inject like the others: the
  module of the command line provides `Gui`. It starts JavaFX with `Platform.startup`, so that there is no
  `Application` class that JavaFX would create itself, and it returns when the window is closed.
- **One build for every platform.** OpenJFX 27 is pinned in the root `pom.xml`. Its jars differ by platform and are
  named by a classifier, which profiles of the root choose from the operating system and the processor of the
  computer that builds: Linux, macOS and Windows on x86-64, Linux and macOS on ARM. The dependencies name the jars
  of the platform themselves, so that the analysis of the dependencies stays as strict as for the other modules.
- **The window is tested in the build, without a screen.** Since version 26, JavaFX can draw in memory
  (`glass.platform=Headless` with the software pipeline). `CollectionWindowTest` uses it to click the real buttons
  and read the real tables, and leaves a picture in `mtg-gui/target/gui/after-open.png`. The command itself needs a
  screen and is not started by a test.
- **No pictures of cards** yet: they would have to be downloaded. A foil has a star in the column of the finish and a
  line of another colour.
