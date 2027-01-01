# How the owner reads a model

The owner reviewed the model of every card of Eighth Edition, one card at a time, next to its oracle text. This is what
they looked for, drawn from every decision of that review. Whoever writes or reviews a model applies these tests before
the owner sees it. [`patterns.md`](patterns.md) has the shapes that the review settled, and
[`decisions.md`](decisions.md) the history.

## The tests

Apply each test to every element, with the oracle text beside it.

### 1. Read it aloud

Read the element as a sentence: its name, then each field name with its value. If a reader who has not seen the card
can understand something else than the card says, the model is wrong, even when the engine does the right thing.

| The model said | It read as | Now |
|---|---|---|
| `Replace[event=…combat damage…, replacement=PreventDamage[damage=All[]]]` | "all damage is prevented" | `Prevent[damage=…, amount=All[], uses=…]` |
| `CantBlock[creatures=…]` | "can't block these creatures" | `CantBlock[affected=…]` |
| `DoesntUntap[permanents=…]` | "never untaps" | `DoesntUntap[affected=…, when=During[part=Step[step=UNTAP], …]]` |
| `AssignAsUnblocked[…]` | "must assign" | `MayAssignAsUnblocked[…]` |

A field name is read right after the name of its element. `CantBlock[blockers=…]` reads "a blocker can't block", which
is nonsense, and `who` reads "can't block who?". Choose the name that can be read only one way.

### 2. Find every word of the card

Go through the oracle text word by word and point at the part of the model that says it. A word with no part is a
finding: "may", "other", "in any order", "during their controllers' untap steps", "except by", "that's still a land".
The reverse holds too: a part of the model with no word of the card is noise (test 5).

When the rules give a word its meaning, say which rule, and keep the vocabulary of the rules: "that's still a land" is
`AddTypes`, because rule 205.1b says that the prior types are retained.

### 3. The card's word, not a paraphrase

When the card or the rules have a word for something, the model has an element with that word. A composition that
happens to mean the same is a translation, and the owner refuses it.

| The card says | Write | Not |
|---|---|---|
| "enters" | `Enters[objects=…]` | `ZoneChange[…, from=ANYWHERE, to=BATTLEFIELD]` |
| "dies" | `Dies[objects=…]` | `ZoneChange[…, from=BATTLEFIELD, to=GRAVEYARD]` |
| "other" | `Other[than=This[]]` | `Not[filter=This[]]` |
| "{G}{G}" | `Symbols[symbols=[GREEN, GREEN]]` | an amount of 2 and a colour |
| "except by three or more creatures" | `Except[blockers=AtLeast[amount=…]]` | `NeedBlockers[minimum=3]`, or "fewer than three" |
| "the exiled cards" | `Exiled[]` | `MovedTo[zone=EXILE]` |

An effect has the name of a verb, of what it does: `RemoveMaximumHandSize`, not `NoMaximumHandSize`.

### 4. One idea, one element

The owner looks for families. Several elements whose names start the same way, or one verb with several effects, are
one element with a sealed value that says what varies: `Discard[what]`, `DealDamage[damage]`, `AddMana[mana]`,
`CantBeBlocked[by]`, `Prevent[amount]`. A name that grows a suffix, such as `CantBeBlockedExceptByAtLeast`, is the sign
that the value is missing. A list that always holds one thing is the same sign.

Do not merge what is different in kind, though:

- Two **events** get two names: `StepBegins` and `PhaseBegins`.
- A **value** that can be of two kinds is wrapped in its kind: `During[part=Step[step=UNTAP]]` or
  `part=Phase[phase=COMBAT]`. A bare `UNTAP` does not say what it is.
- Things that only look alike stay apart: `AnyNumber` is a number that somebody still chooses, so it is not "no limit";
  `Reveal` is something a player does once, so it is not "play with … revealed"; prevention is not replacement (rules
  615 and 614).

### 5. No noise

- A wrapper that adds nothing goes: `Among[objects=This[]]` became `This[]`, `Exactly[amount=Fixed[value=1]]` became
  `Fixed[value=1]`.
- A field with the same value on every card goes, or moves into the name.
- Nothing is said twice: `Move` had a zone in its objects and a `from` beside them.
- But nothing is hidden either. Every field is printed, always. Never promise that a default "is not shown".
- When an element gains a second value, the first one is printed too, and it must be true by the rules: `order=ANY` is
  printed where the card is silent, because rule 401.4 makes it true. Never add a value that means "the card does not
  say".

### 6. Everything is bound where the reader sees it

A reference must show what it refers to. `It[]` exists only inside the `Each[…]` that binds it, as a variable inside its
loop. A reference is named after what happened to the objects: `Sacrificed[]`, `Revealed[]`, `Exiled[]`. A general
reference with a parameter, such as `MovedTo[zone=…]`, is less clear than the word.

### 7. Every answer is proved by a test

When the owner asks "what happens if …", they are checking that the model and the engine agree on a case that the card
implies. Answer from the rules and the code, and if no card test covers the case, write it: creatures that share two
types under Coat of Arms, a Lightning Bolt after Holy Day, Mind Bend on a creature with a granted ability.

A model that reads wrong and an engine that behaves right are two separate facts. Say both.

## How to propose a change

The owner decides every shape. A rename or a new shape that was not asked for is never committed first.

1. **Ground it, in this session.** Quote the rule with its number. Count the cards of Modern that use each wording, with
   `./mtg oracle -f modern`. Look for the element in `docs/decisions.md`: say when it was decided, or that it never was.
2. **Show before and after** as fragments of the printed model, with the words of the card above them, for the card in
   question and for the other wordings of the same family. Include the wordings of later sets that the shape must take.
3. **Look for what exists first**, and say what you found: an element to reuse (`During`, `In`), or to generalise.
4. **Say what you think.** Recommend one option and give its cost. If the owner's idea is the weaker one, say so and
   why; they ask not to be agreed with for the sake of it. If they are right, say that plainly too.
5. **Add the variants that Modern already shows** to a new sealed type, and say which ones are unused and untested.
6. **Ask one question**, alone, at the end. Then implement what was approved, not more.

A name that the owner calls acceptable "for now" is recorded as such in `docs/decisions.md`.

## How to answer a question

- "Why?" and "am I right?": first the answer, then the rule, quoted, then an example with real cards.
- "How does the engine do this?": read the code first, and say what it does, including what the owner may not like.
- Never state something about the code or the model from memory. If it turns out wrong, say so at once.
