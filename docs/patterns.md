# Patterns of the model

How the model of a card is shaped. Every change to `mtg-oracle` follows these patterns, and every review checks them. A
change that needs to break one is a question for the owner first. [`decisions.md`](decisions.md) says when and why each
was decided.

Add a pattern here when a review settles a shape that other elements will meet again. [`review.md`](review.md) says
how the owner reads a model, which is the test that every pattern serves.

## 1. One verb, one element, with a sealed "what"

When one verb of the rules takes several kinds of object, there is one effect, and a sealed interface says what it acts on.
Never two effects for one verb, and never a flag or an enum beside an amount.

```
Discard[players=Subject[index=0], what=CardsOfChoice[amount=Fixed[value=2]]]   "discards two cards"
Discard[players=…,               what=CardsAtRandom[amount=Fixed[value=2]]]   "discards two cards at random"
Discard[players=…,               what=ChosenCards[]]                          "discards that card"
```

```
Sacrifice[players=You[], what=This[]]                                                         "sacrifice this creature"
Sacrifice[players=…,     what=PermanentsOfChoice[quantity=Fixed[value=1], permanents=…]]      "sacrifices a creature"
```

```
DealDamage[source=This[], damage=To[amount=Fixed[value=2], recipients=Subject[index=0]]]       "deals 2 damage to any target"
DealDamage[source=This[], damage=Divided[total=Fixed[value=5], among=Subject[index=0]]]        "deals 5 damage divided as you choose among any number of targets"
DealDamage[source=This[], damage=AllOf[damages=[To[…], To[…]]]]                                "deals 2 damage to any target and 3 damage to you"
```

A list of one, such as `portions=[DamagePortion[…]]`, is a sign that the "what" is missing.

```
AddMana[player=You[], mana=Symbols[symbols=[GREEN, GREEN]]]                                   "Add {G}{G}."
AddMana[player=You[], mana=OneOf[options=[Symbols[symbols=[BLUE]], Symbols[symbols=[BLACK]]]]]   "Add {U} or {B}."
AddMana[player=You[], mana=AnyOneColor[amount=Fixed[value=1]]]                                "Add one mana of any color."
AddMana[player=You[], mana=AnyCombination[amount=Fixed[value=2], of=AnyColor[]]]              "Add two mana in any combination of colors."
```

Printed symbols stay symbols, in their order. A count of them is a translation.

```
"Prevent all combat damage that would be dealt this turn."
Prevent[damage=DealsDamage[sources=Any[], recipients=ANYTHING, kind=COMBAT], amount=All[], uses=ALWAYS]
```

What is prevented is said once, and the amount is an amount of it.

### Variant: a restriction with a `when`

When something can't be done, sometimes only under a condition, there is one element for what can't be done, and `when`
says when: `Always[]`, `Unless[…]`, or any other `Condition`. Never a second element for the conditional form, and never
an "exception" that is usually empty.

```
CantAttack[affected=This[], when=Always[]]                               "This creature can't attack."
CantAttack[affected=This[], when=Unless[condition=Exists[objects=…]]]    "… can't attack unless defending player controls an Island."
CantBlock[affected=This[],  when=Unless[condition=Exists[objects=…]]]    "… can't block unless a creature with greater power also blocks."
DoesntUntap[affected=This[], when=During[part=Step[step=UNTAP], player=You[]]]   "… doesn't untap during your untap step."
```

### Variant: a family is one element

Elements whose names start the same way are one element, and a sealed value says the rest with the words of the card. A
value can wrap another, as `Except` does here and `Unless` does for conditions.

```
CantBeBlocked[affected=This[], by=Anything[]]                                        "can't be blocked"
CantBeBlocked[affected=This[], by=Matching[filter=OfSubtype[subtype=WALL]]]          "can't be blocked by Walls"
CantBeBlocked[affected=This[], by=Except[blockers=Matching[filter=…]]]               "can't be blocked except by Walls"
CantBeBlocked[affected=This[], by=Except[blockers=AtLeast[amount=Fixed[value=3]]]]   "… except by three or more creatures"
```

A name with a growing suffix, such as `CantBeBlockedExceptBy`, is a sign that the value is missing.

## 2. One sentence, one element

Each sentence or clause of the card is an element of its own, in the order of the text. A sentence never hides in a flag
of another element.

```
[Destroy[objects=Subject[index=0]], CantBeRegenerated[objects=Subject[index=0]]]   "Destroy target creature. It can't be regenerated."
```

A clause that defines something for the words before it stands after them, as on the card, and the engine reads it
first. "X is …" is `XIs[amount]` after the instruction that uses X (rule 107.3c):

```
[CreateTokens[…, stats=Creature[power=X[], toughness=X[]], …], XIs[amount=Count[objects=…]]]   "Create an X/X … token, where X is the number of cards in your hand."
[CreateTokens[…, token=CopyOf[original=Exiled[]]], XIs[amount=StatOf[stat=MANA_VALUE, objects=Exiled[]]]]   "{X}, {T}: Create a token that's a copy of the exiled card. X is the mana value of that card."
```

A sentence with its own "if" is an `If` of its own, never the `otherwise` of the sentence before it: "If you had a
card in hand, …" after "draw a card if you had no cards in hand at the beginning of this turn".

Two changes that one sentence makes to the same objects for the same time are one effect:
`Apply[Modify[Subject[index=0], [ChangeController[player=You[]], GainAbility[ability=HASTE]]], UNTIL_END_OF_TURN]` for
"Until end of turn, you gain control of target creature and it gains haste."

## 3. A condition is a `Condition`

What may or may not be true is a `Condition`, in `If`, in a static ability or in a trigger. An effect never carries two
lists of which one is always empty. A restriction takes its condition as `when` (pattern 1).

```
If[condition=Pays[player=You[], cost=…], then=[…], otherwise=[]]                     "You may pay {1}. If you do, …"
If[condition=Unless[condition=Pays[player=…, cost=…]], then=[Counter[…]], otherwise=[]]   "Counter target spell unless its controller pays {3}."
```

## 4. Say it directly

When the card says one thing, the model has one element for it, not a composition that happens to mean the same.

| The card says | Write | Not |
|---|---|---|
| "you control a creature" | `Exists[objects=…]` | `Compare[Count[…], AT_LEAST, Fixed[value=1]]` |
| "you control no artifacts" | `Unless[condition=Exists[objects=…]]` | `Compare[Count[…], EQUAL, Fixed[value=0]]` |
| "two or more … are tied for greatest" | `Tied[extreme=GREATEST, stat=…, cards=…]` | `Compare[Count[…], AT_LEAST, Fixed[value=2]]` |
| "untapped" | `UNTAPPED` | `Not[filter=TAPPED]` |
| "other Elf creatures" | `Other[than=This[]]` | `Not[filter=This[]]` |
| "during your turn" | `DuringTurnOf[player=You[]]` | a `During` for every part of the turn |
| "enters" | `Enters[objects=…]` | `ZoneChange[…, from=ANYWHERE, to=BATTLEFIELD]` |
| "dies" | `Dies[objects=…]` | `ZoneChange[…, from=BATTLEFIELD, to=GRAVEYARD]` |
| "the exiled cards" | `Exiled[]` | `MovedTo[zone=EXILE]` |
| "you may have this creature assign …" | `MayAssignAsUnblocked[…]` | `AssignAsUnblocked[…]` |

`ZoneChange[objects, from, to]` is for the events whose card names the zones: "is put into a graveyard from the
battlefield".

## 5. Nothing that the card does not say

- No default of the rules, and no value that is the same on every use. When a second value appears, the first one is
  printed too, and it must be true by the rules: `OnTop[zone=…, order=ANY]` also where the card names no order (rule
  401.4), next to `order=RANDOM`. Never a value that means "the card does not say".
- No wrapper that adds nothing. A reference to objects is itself a description of them: `Enters[objects=This[]]`,
  `CantBeBlocked[affected=Enchanted[], …]`. References to players are not.
- What a card may add goes in a list that is empty when it adds nothing: `Battlefield[entering=[]]` for "onto the
  battlefield", `Battlefield[entering=[Tapped[]]]` for "onto the battlefield tapped"; `Exile[objects=…, exiling=[]]` for
  "exile", `Exile[objects=…, exiling=[FaceDown[]]]` for "exile … face down".
- Who exiles is in the same list, wherever the card names the player:
  `Exile[objects=…, exiling=[By[player=Subject[index=0]]]]` for "target player exiles a card from their graveyard", and
  nothing for "exile target card".
- No word that the parent element already says: `SpellCast[spells=OfColor[color=RED]]`, without `SPELL`.
- No step that only the engine needs. The engine does that work from the rules: a source "of your choice" is named once,
  and the engine checks its colour again when it would deal damage (rule 609.7b).

- The zone of objects is said once, with the objects: `Objects[zone=…, filter=…]` for a description, the zone of the
  target for a target, and `In[zone=…, objects=…]` for objects that are named otherwise, as in "this card from your
  graveyard": `In[zone=Graveyard[player=You[]], objects=This[]]`. An effect never has a zone of its own beside them.

## 6. Name the thing itself

- A zone is named with its player: `Library[player=You[]]`, `Hand[player=…]`, `Top[amount=…, zone=Library[…]]`.
- An effect has the name of its verb in the rules: `Counter` (rule 701.6a), not `CounterSpell`; `Exile[objects, exiling]`
  (rule 701.13a), not `Move[objects, destination=Exile[…]]`. `Move[objects, destination]` is for the words that name a
  zone: "return … to its owner's hand", "put … on top of your library", "put … onto the battlefield". A continuous effect
  is named after what it does: `RemoveMaximumHandSize`, not `NoMaximumHandSize`; `PlayWithRevealed[cards=…]`, not
  `HandsRevealed`.
- Two events have two names: `StepBegins[step=UPKEEP, …]` and `PhaseBegins[phase=COMBAT, …]`. A value that can be of
  two kinds is wrapped in its kind: `During[part=Step[step=UNTAP], …]`, `During[part=Phase[phase=COMBAT], …]`.
- A reference has the name of the words that it stands for: `Found[]`, `Revealed[]`, `LookedAt[]`, `ChosenCards[]`.
- Two different things never share a name: `EventAmount[]` is a number, `FromEvent[role=…]` is an object or a player.

- A number is always an `Amount`: `AtLeast[amount=Fixed[value=3]]`, `Times[factor=Fixed[value=2], amount=…]`, never a
  bare `3`.
- A constant never has a pronoun. What belongs to a player names the player:
  `ControlPlayer[…, during=NextTurnOf[player=Subject[index=0]]]` for "during that player's next turn", not
  `THEIR_NEXT_TURN`.
- Two elements that say the same thing about something take the same type for it: `SpendOnly[mana, on=X[]]` and
  `SpendAsAnyColor[players, mana, on=ActivationCosts[sources=…]]` both take a `ManaUse`.
- "That player" is the player of the event, `FromEvent[role=PLAYER]`, so the event names its player:
  `Discard[player=EachPlayer[group=OPPONENTS], cards=Any[]]`.

- A field is named so that it can be read only one way after the name of its element. The creatures that a restriction
  is said of are `affected`, the word of rule 611.2c: `CantBlock[affected=…]`. Not `creatures`, which could be the
  creatures that they can't block, and not `blockers`, which they are not.

## 7. What is referred back to is a subject

Instructions name their subjects once, in `subjects`, and effects refer to them by position with `Subject[index]`.

- **A target is a subject**: `Target[quantity, kind]`, chosen when the spell or ability is put onto the stack. There is
  no other way to refer to a target.
- **Anything else is a subject only when later words refer back to it**: "They can't be regenerated", or "that
  creature" in a delayed ability. A group that is mentioned once stays where it is mentioned.
- **A subject that is not a target is fixed at its first use**, and before a delayed ability is created: it means the
  same objects and players from then on (rules 608.2c and 603.7c).
- A delayed ability has no subjects of its own for what the words before it were about: it uses the positions of the
  instructions that create it.
- Never repeat a selection to say "they", and never add an element such as `Earlier` or `Those` for one sentence.
- A player who is described, and whom the words that follow call "they" or "the player", is a subject too: "that
  creature's controller reveals cards from the top of their library …. The player puts …" has the subject
  `ControllerOf[objects=Subject[index=0]]`, and says `Subject[index=1]` afterwards.
- What changes while the instructions are followed is a reference, not a subject, because a subject is fixed:
  `JustExiled[]` and `TiedPlayers[]` in a process that is repeated, `LastRevealed[]` for "that card" after "reveal
  cards … until you reveal a land card". "The rest" is then the revealed cards other than it:
  `Every[Objects[zone=Library[…], filter=AllOf[filters=[Revealed[], Other[than=LastRevealed[]]]]]]`, never a selection
  that is only right because the card already left.
- What an event was about is bound when the ability triggers: "both creatures", after "whenever equipped creature
  blocks or becomes blocked by a creature", are `Together[[FromEvent[role=OBJECT], FromEvent[role=OTHER_CREATURE]]]`,
  not `Equipped[]`, which is whatever the Equipment is attached to later (rule 603.2).

```
"Destroy target nonblack creature. It can't be regenerated."
Plain[subjects=[Target[quantity=Fixed[value=1], kind=Objects[…]]],
      effects=[Destroy[objects=Subject[index=0]], CantBeRegenerated[objects=Subject[index=0]]]]

"Destroy all creatures. They can't be regenerated."
Plain[subjects=[Every[objects=Objects[zone=BATTLEFIELD, filter=OfType[type=CREATURE]]]],
      effects=[Destroy[objects=Subject[index=0]], CantBeRegenerated[objects=Subject[index=0]]]]

"Whenever this creature blocks or becomes blocked by a creature, destroy that creature at end of combat."
Plain[subjects=[FromEvent[role=OTHER_CREATURE]],
      effects=[Delay[ability=Triggered[event=…, instructions=Plain[subjects=[], effects=[Destroy[objects=Subject[index=0]]]]], duration=None[]]]]

"Destroy all lands."                                   nothing refers back, so there is no subject
Plain[subjects=[], effects=[Destroy[objects=Every[objects=…]]]]
```

A damage event takes a subject as its recipients, for "any target": `DealsDamage[sources=Any[], recipients=Subject[index=0], kind=ANY]`.

### Variant: `Each` binds `It`

When what is said about a group is different for each of its objects, the group is `Each[objects=…]`, and `It[]` is the
one object that it is at. `It` is declared inside `Each` (`Selection.Each.It`), and it never appears without an `Each`
around it: a variable is always bound where the reader can see it. A group for which nothing differs stays `Every[…]`.

```
"Each creature gets +1/+1 for each other creature on the battlefield that shares at least one creature type with it."
Modify[objects=Each[objects=Objects[zone=BATTLEFIELD, filter=OfType[type=CREATURE]]],
       modifications=[ForEach[count=Count[objects=Objects[zone=BATTLEFIELD, filter=AllOf[filters=[
           OfType[type=CREATURE], Other[than=It[]], SharesWith[characteristic=CREATURE_TYPE, other=It[]]]]]], change=…]]]

"Each spell costs {3} more to cast except during its controller's turn."
CostMore[spells=Each[objects=Objects[zone=STACK, filter=SPELL]], mana=ManaCost[symbols=[Generic[amount=3]]],
         when=Unless[condition=DuringTurnOf[player=ControllerOf[objects=It[]]]]]

"Return all creatures to their owners' hands."
Move[objects=Each[objects=Objects[zone=BATTLEFIELD, filter=OfType[type=CREATURE]]],
     destination=Hand[player=OwnerOf[objects=It[]]]]

"Put two target lands on top of their owners' libraries."      a subject needs no Each
Move[objects=Subject[index=0], destination=OnTop[zone=Library[player=OwnerOf[objects=Subject[index=0]]]]]
```

## 8. A choice is an effect, and its result a reference

The player chooses with a `Choose…` effect, and later text refers to the result with a `Chosen…` element.

```
ChooseCreatureType[player=You[]]  …  OfSubtype[subtype=ChosenCreatureType[]]
ChooseColor[player=You[]]         …  OfColor[color=ChosenColor[]]
ChooseCardName[player=…]          …  WithName[name=ChosenCardName[]]
```

## 9. "As … enters" is a replacement

"As this enters, choose …" replaces entering with entering and something more (rule 614.1c):
`Replace[event=Enters[objects=This[]], replacement=DoAlso[effects=[ChooseCreatureType[player=You[]]]]]`.

Prevention is not replacement: it has its own element, `Prevent[damage, amount, uses]` (rules 615.1 and 614.1).

## 10. Booleans

Prefer an element to a boolean. Where a boolean stays, it is positive, and its usual value is a default of a second
constructor.
