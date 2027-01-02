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
first is now parsed once, and what follows is a function of it, as in `Clauses.OBJECT_CLAUSE` and
`Statics.ABOUT_OBJECTS`. The same goes for lists, for which `Lists` contains all the forms. dot-parse calls the skipping
predicate before everything that it looks for, so `ReadingOnceTest` counts these calls: unlike time, they are the same on
each run.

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
  that was true then (rules 500.1 and 608.2i). "If you had a card in hand", in the next sentence, is the `otherwise`
  of the same `If`: a player who had a card is one who did not have none. The engine remembers only the number of
  cards in each hand as the turn began, and fails explicitly on any other condition.
- "That spell or ability's controller" is `ControllerOf[FromEvent[role=SPELL_OR_ABILITY]]`: the role is new, for what
  an object becomes the target of (rule 115.1). `SOURCE` was refused: it is the source of damage.
- A prevention effect says what happens right after it prevented damage in `then`, which is empty for most:
  `Prevent[damage, amount, uses, then=[GainLife[players=You[], amount=PreventedDamage[]]]]` for "You gain life equal
  to the damage prevented this way" (rule 615.5). A second effect after the `Apply` was refused: the life is gained
  when the damage is prevented, not when the spell resolves. A shield for "the next time" a source would deal damage
  prevents all the damage that the source deals at that time (rule 615.8), and the life is gained once for all of it.
- "The player with the lowest life total" is `WithLowestLifeTotal[chooserIfTied]` (rules 119.1 and 608.2d). The
  sentence "if two or more players are tied for lowest life total, you choose one of them" is its field; without
  that sentence the text fails, because nothing says who would choose. The name of the field is accepted for now.
- "Each noncreature artifact is an artifact creature with power and toughness each equal to its mana value" is a
  `Modify` of `Each[…]` with `AddTypes` and `SetPowerAndToughness[Each[StatOf[MANA_VALUE, It[]]]]`: "artifact
  creature" keeps the other types (rule 205.1b), and the artifacts that it applied to in layer 4 are the ones whose
  size it sets in layer 7b (rule 613.6).
- "Spend only black mana on X" is the static ability `SpendOnly[mana, on=X[]]` of the spell (rules 107.3a and
  601.2h). `on` is the `X` of the amounts; "to cast this spell" will be another value of it. The engine fails
  explicitly when an effect changes the cost of such a spell, because the changed cost no longer shows its X.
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
