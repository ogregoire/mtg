# Patterns of the model

How the model of a card is shaped. Every change to `mtg-oracle` follows these patterns, and every review checks them. A
change that needs to break one is a question for the owner first. [`decisions.md`](decisions.md) says when and why each
was decided.

Add a pattern here when a review settles a shape that other elements will meet again.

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
CantAttack[affected=Among[objects=This[]], when=Always[]]                               "This creature can't attack."
CantAttack[affected=Among[objects=This[]], when=Unless[condition=Exists[objects=…]]]    "… can't attack unless defending player controls an Island."
CantBlock[affected=Among[objects=This[]],  when=Unless[condition=Exists[objects=…]]]    "… can't block unless a creature with greater power also blocks."
```

## 2. One sentence, one element

Each sentence or clause of the card is an element of its own, in the order of the text. A sentence never hides in a flag
of another element.

```
[Destroy[objects=Subject[index=0]], CantBeRegenerated[objects=Subject[index=0]]]   "Destroy target creature. It can't be regenerated."
```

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
| "untapped" | `UNTAPPED` | `Not[filter=TAPPED]` |
| "other Elf creatures" | `Other[than=This[]]` | `Not[filter=Among[objects=This[]]]` |
| "during your turn" | `DuringTurnOf[player=You[]]` | `During[parts=[every part], player=You[]]` |

## 5. Nothing that the card does not say

- No default of the rules, and no value that is the same on every use.
- What a card may add goes in a list that is empty when it adds nothing: `Battlefield[entering=[]]` for "onto the
  battlefield", `Battlefield[entering=[Tapped[]]]` for "onto the battlefield tapped".
- No word that the parent element already says: `SpellCast[spells=OfColor[color=RED]]`, without `SPELL`.
- No step that only the engine needs. The engine does that work from the rules: a source "of your choice" is named once,
  and the engine checks its colour again when it would deal damage (rule 609.7b).

- The zone of objects is said once, with the objects: `Objects[zone=…, filter=…]` for a description, the zone of the
  target for a target, and `In[zone=…, objects=…]` for objects that are named otherwise, as in "this card from your
  graveyard": `In[zone=Graveyard[player=You[]], objects=This[]]`. An effect never has a zone of its own beside them.

## 6. Name the thing itself

- A zone is named with its player: `Library[player=You[]]`, `Hand[player=…]`, `Top[amount=…, zone=Library[…]]`.
- An effect has the name of its verb in the rules: `Counter` (rule 701.6a), not `CounterSpell`.
- A reference has the name of the words that it stands for: `Found[]`, `Revealed[]`, `LookedAt[]`, `ChosenCards[]`.
- Two different things never share a name: `EventAmount[]` is a number, `FromEvent[role=…]` is an object or a player.

- A number is always an `Amount`: `NeedBlockers[attackers=…, minimum=Fixed[value=3]]`, never a bare `3`.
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
`Replace[event=…enters…, replacement=DoAlso[effects=[ChooseCreatureType[player=You[]]]]]`.

## 10. Booleans

Prefer an element to a boolean. Where a boolean stays, it is positive, and its usual value is a default of a second
constructor.
