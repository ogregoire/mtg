package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.one;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.PhaseReference;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Stat;
import be.imgn.mtg.oracle.value.WordKind;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** What spells and abilities do as they resolve. */
@Rule("608.2c")
final class Clauses {
    /** Where "return" moves objects, which depends on those objects when the text names their owner. */
    static final Parser<Function<Selection.OfObjects, Destination>> TO = anyOf(
            phrase("to its owner's hand").thenReturn(moved -> new PlayerZone.Hand(ownerOf(moved))),
            phrase("to their owners' hands", "to their owner's hand")
                    .thenReturn(moved -> new PlayerZone.Hand(new Selection.OwnerOf(moved))),
            phrase("to your hand").thenReturn(_ -> new PlayerZone.Hand(new Selection.You())),
            phrase("to the battlefield tapped").thenReturn(_ -> CardClauses.TAPPED),
            phrase("to the battlefield").thenReturn(_ -> new Destination.Battlefield()));

    static final Parser<Phrase<Effect>> MOVES = Parser.anyOf(
            opening("return")
                    .then(phrase("this card from your graveyard to your hand"))
                    .thenReturn(Phrase.of(new Effect.Move(
                            new Selection.This(),
                            new PlayerZone.Graveyard(new Selection.You()),
                            new PlayerZone.Hand(new Selection.You())))),
            sequence(
                    opening("return").then(References.OBJECTS),
                    TO,
                    (objects, destination) -> objects.<Effect>map(moved -> move(moved, destination))),
            opening("exile")
                    .then(References.OBJECTS)
                    .map(objects -> objects.map(moved -> new Effect.Move(moved, new Destination.Exile()))));

    /** Where "put" moves objects. */
    @Rule({"110.5b", "401.4"})
    static final Parser<Function<Selection.OfObjects, Destination>> PUT_WHERE = Parser.anyOf(
            phrase("onto the battlefield tapped").thenReturn(_ -> CardClauses.TAPPED),
            phrase("onto the battlefield").thenReturn(_ -> new Destination.Battlefield()),
            phrase("on top of its owner's library")
                    .thenReturn(moved -> new Destination.OnTop(new PlayerZone.Library(ownerOf(moved)))),
            phrase("on top of their owners' libraries", "on top of their owner's library")
                    .thenReturn(moved -> new Destination.OnTop(new PlayerZone.Library(new Selection.OwnerOf(moved)))));

    static final Parser<Phrase<Effect>> PUT = sequence(
            opening("put").then(anyOf(References.CHOSEN, References.TARGET_OBJECT)),
            PUT_WHERE,
            (objects, destination) -> objects.map(moved -> move(moved, destination)));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> TAP_OR_UNTAP = onObjects(
            "tap or untap",
            objects -> new Effect.ChooseOne(
                    new Selection.You(),
                    List.of(List.of(new Effect.Tap(objects)), List.of(new Effect.Untap(objects)))));

    @Rule({"111.3", "111.4", "701.7a"})
    static final Parser<Phrase<Effect>> CREATE_TOKENS = sequence(
            opening("create").then(Parser.anyOf(phrase("a", "an").thenReturn(Amount.of(1)), Amounts.NUMBER)),
            TokenTexts.CREATURE,
            (amount, token) -> Phrase.of(new Effect.CreateTokens(new Selection.You(), amount, token)));

    @Rule({"701.19a", "701.19b"})
    static final Parser<Phrase<Effect>> REGENERATE = onObjects("regenerate", Effect.Regenerate::new);

    static final Parser<CounterKind> COUNTER = sequence(
            sequence(one("[+-]"), digits(), Clauses::signed),
            string("/").then(sequence(one("[+-]"), digits(), Clauses::signed)),
            CounterKind.PowerToughness::new);

    @Rule("122.6")
    static final Parser<Phrase<Effect>> COUNTERS = sequence(
            opening("put").then(Parser.anyOf(phrase("a").thenReturn(Amount.of(1)), Amounts.NUMBER)),
            COUNTER.followedBy(phrase("counters on", "counter on")),
            References.OBJECTS,
            (amount, kind, objects) -> objects.map(on -> new Effect.PutCounters(on, amount, kind)));

    @Rule("611.2")
    static final Parser<Function<Selection.OfObjects, Effect>> CHANGE = Changes.CHANGES
            .followedBy(phrase("until end of turn"))
            .map(changes -> changed ->
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN));

    /** A group that is described without "all", as in "Creatures you control get +1/+1 until end of turn". */
    static final Parser<Phrase<Effect>> GROUP_CHANGE =
            sequence(sentenceNoun(), CHANGE, (group, change) -> Phrase.of(change.apply(group)));

    static final Parser<Function<Selection.OfObjects, Effect>> CANT_BLOCK = phrase("can't block")
            .followedBy(Words.THIS_TURN)
            .thenReturn(blockers -> new Effect.Apply(
                    new Continuous.CantBlock(new ObjectFilter.Among(blockers)), Duration.Fixed.UNTIL_END_OF_TURN));

    @Rule({"118.12a", "701.6a"})
    static final Parser<Phrase<Effect>> COUNTER_SPELL = sequence(
            opening("counter").then(References.OBJECTS),
            phrase("unless its controller pays").then(Costs.MANA).optional(),
            (objects, cost) -> objects.map(spell -> {
                var counter = new Effect.Counter(spell);
                return cost.<Effect>map(price -> unless(new Selection.ControllerOf(spell), price, List.of(counter)))
                        .orElse(counter);
            }));

    /** What "you" do, or what the controller is told to do, as in "draw a card". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> YOUR_ACTION = playerAction(Words::opening);

    /** What another player does, as in "draws a card". It needs a subject, because it is never about the controller. */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> THEIR_ACTION = Parser.anyOf(
            playerAction(verb -> phrase(verb + "s")),
            phrase("discards")
                    .then(CardClauses.FOUND)
                    .map(cards -> players -> cards.map(discarded -> new Effect.Discard(players, discarded))),
            phrase("discards all cards of that color")
                    .thenReturn(players -> Phrase.of(new Effect.Discard(
                            players, inHand(players, new ObjectFilter.OfColor(new ColorChoice.ChosenColor()))))),
            phrase("reveals their hand").thenReturn(players -> scope -> {
                scope.mention(new Selection.Revealed());
                return new Effect.Reveal(players, inHand(players, new ObjectFilter.Any()));
            }),
            phrase("skips their next combat phase")
                    .thenReturn(players -> Phrase.of(new Effect.SkipPhase(players, Phase.COMBAT))));

    @Rule("120.1")
    static final Parser<Phrase<Damage.To>> PORTION = sequence(
            Amounts.NUMBER.followedBy(phrase("damage to")),
            References.RECIPIENT,
            (amount, recipient) -> recipient.map(dealtTo -> new Damage.To(amount, dealtTo)));

    /** More groups that are dealt the same damage. What comes after "and" can also begin another clause. */
    static final Parser<Phrase<Selection>> OTHER_RECIPIENT = Parser.<Phrase<Selection>>anyOf(
                    References.EVERY.map(objects -> objects.map(all -> all)),
                    References.PLAYERS.map(players -> players.map(all -> all)))
            .notFollowedBy(anyOf(THEIR_ACTION, YOUR_ACTION, Changes.VERB), "the rest of another clause");

    static final Parser<Phrase<List<Damage.To>>> PORTIONS = PORTION.<Phrase<List<Damage.To>>>map(
                    portion -> portion.map(List::of))
            .optionallyFollowedBy(
                    phrase("and")
                            .then(Parser.<UnaryOperator<Phrase<List<Damage.To>>>>anyOf(
                                    PORTION.map(other -> first -> concat(List.of(first, other.map(List::of)))),
                                    OTHER_RECIPIENT.map(other -> first -> alsoTo(first, other)))),
                    (first, more) -> more.apply(first));

    /** What follows the source of damage. */
    @Rule("120.1")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<Effect>>> DAMAGE = phrase("deals")
            .then(Parser.anyOf(
                    Amounts.NUMBER
                            .followedBy(phrase("damage divided as you choose among any number of targets"))
                            .map(total -> source -> scope -> new Effect.DealDamage(
                                    source.in(scope),
                                    new Damage.Divided(
                                            total,
                                            scope.target(new Target(
                                                    new Quantity.AnyNumber(), new TargetKind.AnyTarget()))))),
                    PORTIONS.map(portions ->
                            source -> scope -> new Effect.DealDamage(source.in(scope), damage(portions.in(scope)))),
                    phrase("damage equal to the sacrificed creature's power to")
                            .then(References.RECIPIENT)
                            .map(recipient -> source -> scope -> new Effect.DealDamage(
                                    source.in(scope),
                                    new Amount.StatOf(Stat.POWER, new Selection.Sacrificed()),
                                    recipient.in(scope))),
                    sequence(
                            phrase("damage to").then(References.RECIPIENT),
                            Amounts.EQUAL_TO,
                            (recipient, amount) -> source -> scope -> {
                                var dealer = source.in(scope);
                                var dealtTo = recipient.in(scope);
                                return new Effect.DealDamage(dealer, amount.in(scope), dealtTo);
                            })));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> CHOOSE_COLOR =
            opening("choose a color").thenReturn(Phrase.of(new Effect.ChooseColor(new Selection.You())));

    @Rule({"105.3", "608.2d"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> BECOMES_CHOSEN_COLOR = phrase(
                    "becomes the color of your choice until end of turn")
            .thenReturn(changed -> List.of(
                    new Effect.ChooseColor(new Selection.You()),
                    new Effect.Apply(
                            new Continuous.Modify(
                                    changed,
                                    List.of(new Modification.SetColors(Set.of(new ColorChoice.ChosenColor())))),
                            Duration.Fixed.UNTIL_END_OF_TURN)));

    /** Everything that objects do, or that happens to them, after their description. */
    static final Parser<Phrase<List<Effect>>> OBJECT_CLAUSE = sequence(
            References.OBJECTS,
            Parser.<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>anyOf(
                    DAMAGE.map(damage -> source -> damage.apply(source).map(List::of)),
                    anyOf(CHANGE, CANT_BLOCK)
                            .map(effect -> objects -> objects.map(effect).map(List::of)),
                    BECOMES_CHOSEN_COLOR.map(effects -> objects -> objects.map(effects))),
            (objects, clause) -> clause.apply(objects));

    @Rule({"611.2a", "612.2"})
    static final Parser<Phrase<List<Effect>>> CHANGE_TEXT = opening("change the text of")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("by replacing all instances of one color word with another"
                    + " or one basic land type with another"))
            .map(objects -> objects.map(changed -> List.of(new Effect.Apply(
                    new Continuous.Modify(
                            changed,
                            List.of(new Modification.ReplaceWord(Set.of(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)))),
                    Duration.Fixed.INDEFINITE))));

    static final Parser<Phrase<Effect>> SACRIFICE_ALL = opening("sacrifice all")
            .then(Nouns.PERMANENT)
            .map(filter -> Phrase.of(new Effect.Sacrifice(
                    new Selection.You(), new Selection.Every(new Objects(Zone.BATTLEFIELD, filter)))));

    @Rule("500.8")
    static final Parser<Phrase<List<Effect>>> PHASES = opening("after this main phase")
            .followedBy(",")
            .followedBy(phrase("there is an additional combat phase followed by an additional main phase"))
            .thenReturn(Phrase.of(List.of(new Effect.AddPhases(
                    PhaseReference.THIS_MAIN_PHASE, List.of(Phase.COMBAT, Phase.POSTCOMBAT_MAIN)))));

    static final Parser<Phrase<List<Effect>>> DRAW_DIFFERENCE = opening("if")
            .then(References.TARGET_PLAYERS)
            .followedBy(phrase("has more cards in hand than you, draw cards equal to the difference"))
            .map(player -> player.map(target -> {
                var theirs = cardsInHand(target);
                var yours = cardsInHand(new Selection.You());
                var difference = new Amount.Sum(List.of(theirs, new Amount.Times(-1, yours)));
                return List.of(new Effect.If(
                        new Condition.Compare(theirs, Comparison.GREATER, yours),
                        List.of(new Effect.Draw(new Selection.You(), difference)),
                        List.of()));
            }));

    /** Everything that other players do, may do, or get, after their description. */
    static final Parser<Phrase<List<Effect>>> PLAYER_CLAUSE = sequence(
            References.PLAYERS,
            Parser.<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>>anyOf(
                    phrase("may")
                            .then(anyOf(
                                    CardClauses.MAY_PUT_FROM_HAND.map(put -> players -> players.map(put)),
                                    YOUR_ACTION.map(action -> players -> may(players, action)))),
                    ManaClauses.ADDITIONAL.map(add -> players -> players.map(add)),
                    CardClauses.REPLACE_HAND.map(replace -> players -> players.map(replace)),
                    actions(THEIR_ACTION).map(actions -> players -> sameSubject(players, actions))),
            (players, clause) -> clause.apply(players));

    static final Parser<Phrase<List<Effect>>> YOUR_ACTIONS = anyOf(
            sequence(References.YOU, actions(YOUR_ACTION), Clauses::sameSubject),
            YOUR_ACTION.map(action -> action.apply(new Selection.You()).map(List::of)));

    static final Parser<Phrase<Effect>> SACRIFICE_OBJECT = opening("sacrifice")
            .then(anyOf(References.THIS_OBJECT, phrase("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it)))
            .map(object -> object.map(sacrificed -> new Effect.Sacrifice(new Selection.You(), sacrificed)));

    static final Parser<Phrase<List<Effect>>> SIMPLE = anyOf(
            Parser.anyOf(
                            onObjects("destroy", Effect.Destroy::new),
                            onObjects("tap", Effect.Tap::new),
                            opening("untap")
                                    .then(anyOf(References.OBJECTS, References.CHOSEN))
                                    .map(objects -> objects.<Effect>map(Effect.Untap::new)),
                            COUNTER_SPELL,
                            onObjects("change the target of", Effect.ChangeTarget::new),
                            REGENERATE,
                            MOVES,
                            PUT,
                            COUNTERS,
                            SACRIFICE_OBJECT,
                            CardClauses.SEARCH,
                            CardClauses.FOUND_CARDS,
                            CardClauses.SHOW,
                            CardClauses.CHOOSE_CARD,
                            TAP_OR_UNTAP,
                            DamageClauses.PREVENTION,
                            CHOOSE_COLOR,
                            SACRIFICE_ALL,
                            CREATE_TOKENS,
                            GROUP_CHANGE)
                    .map(effect -> effect.map(List::of)),
            ManaClauses.ADD.map(Phrase::of),
            PHASES,
            CardClauses.SORT_CARDS,
            DamageClauses.PREVENT_FROM_SOURCE,
            DamageClauses.REDIRECT,
            OBJECT_CLAUSE,
            CHANGE_TEXT,
            DRAW_DIFFERENCE,
            PLAYER_CLAUSE,
            YOUR_ACTIONS);

    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> MAY = opening("you may")
            .then(SIMPLE)
            .map(effects -> effects.map(all -> List.of(new Effect.May(new Selection.You(), all))));

    /** A cost, with the verb that an effect uses for it. */
    static final Parser<Phrase<Cost>> PAYMENT = anyOf(
            phrase("pay").then(Costs.MANA).map(Phrase::of),
            Costs.ACTION.map(component -> component.map(part -> new Cost(List.of(part)))));

    /** What follows effects that happen only if "you" don't pay. */
    @Rule("118.12a")
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_YOU = phrase("unless you")
            .then(PAYMENT)
            .map(cost -> effects -> scope -> {
                var otherwise = effects.in(scope);
                return List.of(unless(new Selection.You(), cost.in(scope), otherwise));
            });

    /** The moment at which a delayed triggered ability does something. */
    @Rule({"511.2", "513.1", "603.7a"})
    static final Parser<TurnPart> LATER = anyOf(
            phrase("at end of combat").thenReturn(TurnPart.END_OF_COMBAT),
            phrase("at the beginning of the next end step").thenReturn(TurnPart.END));

    static final Parser<UnaryOperator<Phrase<List<Effect>>>> DELAYED = LATER.map(part -> effects -> scope -> {
        var delayed = effects.in(scope.later());
        return List.of(new Effect.Delay(
                new Ability.Triggered(
                        new EventPattern.TurnPartBegins(part, new Selection.EachPlayer(PlayerGroup.ALL)),
                        new Condition.Always(),
                        new Instructions.Plain(List.of(), delayed)),
                new Duration.None()));
    });

    static final Parser<Phrase<List<Effect>>> CLAUSE = anyOf(
            MAY, SIMPLE.optionallyFollowedBy(anyOf(UNLESS_YOU, DELAYED), (effects, change) -> change.apply(effects)));

    /** One or more instructions. "Then" says only that they are followed in order, which they always are. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> SENTENCE = sequence(
                    anyOf(phrase("Then").then(CLAUSE), CLAUSE),
                    anyOf(string(",").then(anyOf(phrase("then"), phrase("and"))), phrase("and"), string(","))
                            .then(CLAUSE)
                            .zeroOrMore(),
                    (first, others) -> concat(prepend(first, others)))
            .followedBy(".");

    @Rule("118.12")
    static final Parser<Phrase<List<Effect>>> IF_PAID = sequence(
            opening("you may")
                    .then(PAYMENT)
                    .followedBy(".")
                    .followedBy(phrase("If you do"))
                    .followedBy(","),
            SENTENCE,
            (cost, effects) -> scope -> {
                var price = cost.in(scope);
                return List.of(
                        new Effect.If(new Condition.Pays(new Selection.You(), price), effects.in(scope), List.of()));
            });

    /** Permanents become creatures, and keep their other types. */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<Phrase<List<Effect>>> ANIMATION = sequence(
            References.EVERY.followedBy(phrase("become")),
            Changes.CREATURE.followedBy(phrase("until end of turn")).followedBy("."),
            phrase("They're still").then(Nouns.TYPE).followedBy("."),
            (objects, changes, _) -> objects.map(changed -> List.of(
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN))));

    /** A sentence about the destruction before it. */
    @Rule({"608.2c", "701.19c"})
    static final Parser<String> NO_REGENERATION = phrase(
                    "It", "They", "That creature", "The creature", "A creature destroyed this way")
            .followedBy(phrase("can't be regenerated"))
            .followedBy(".");

    /** Everything that a spell or ability does. */
    static final Parser<Phrase<List<Effect>>> EFFECTS = sequence(
                    anyOf(
                            IF_PAID,
                            ANIMATION,
                            CardClauses.DEPENDING_ON_TYPE,
                            CardClauses.NAME_AND_REVEAL,
                            Processes.COIN_FLIPS,
                            Processes.AUCTION,
                            SENTENCE.optionallyFollowedBy(ManaClauses.INSTEAD, (usual, instead) -> usual.map(instead))),
                    NO_REGENERATION.optional(),
                    (effects, restriction) -> restriction.isEmpty() ? effects : withoutRegeneration(effects))
            .atLeastOnce()
            .map(Clauses::concat);

    private Clauses() {}

    @Rule("108.3")
    private static Selection.OfPlayers ownerOf(Selection.OfObjects moved) {
        return new Selection.OwnerOf(moved);
    }

    /**
     * Moves objects. When the destination depends on each object of a group, as in "to their owners' hands", the group
     * is taken one object at a time, and the destination is about that one.
     */
    @Rule({"108.3", "608.2f"})
    private static Effect move(Selection.OfObjects moved, Function<Selection.OfObjects, Destination> to) {
        var isGroup =
                moved instanceof Selection.Every || moved instanceof Selection.Chosen || moved instanceof Selection.Top;
        var forOne = to.apply(new Selection.Each.It());
        if (!isGroup || forOne.equals(to.apply(moved))) {
            return new Effect.Move(moved, to.apply(moved));
        }
        return new Effect.Move(
                new Selection.Each(moved instanceof Selection.Every(var objects) ? objects : moved), forOne);
    }

    private static Phrase<List<Effect>> may(
            Phrase<Selection.OfPlayers> subject, Function<Selection.OfPlayers, Phrase<Effect>> action) {
        return scope -> {
            var players = subject.in(scope);
            return List.of(new Effect.May(players, List.of(action.apply(players).in(scope))));
        };
    }

    /** Actions with the same subject. "Then" says only that they are followed in order, which they always are. */
    @Rule("608.2c")
    private static <T> Parser<List<T>> actions(Parser<T> action) {
        return Lists.joinedList(action, phrase("and", "then"));
    }

    /**
     * What players do, whoever they are.
     *
     * @param verb matches a verb in the right person
     */
    private static Parser<Function<Selection.OfPlayers, Phrase<Effect>>> playerAction(
            Function<String, Parser<String>> verb) {
        return Parser.anyOf(
                verb.apply("draw")
                        .then(Amounts.CARDS)
                        .map(amount -> players -> Phrase.of(new Effect.Draw(players, amount))),
                verb.apply("discard")
                        .then(Amounts.CARDS)
                        .map(amount ->
                                players -> Phrase.of(new Effect.Discard(players, new Discarded.CardsOfChoice(amount)))),
                verb.apply("mill")
                        .then(Amounts.CARDS)
                        .map(amount -> players -> Phrase.of(new Effect.Mill(players, amount))),
                verb.apply("shuffle").thenReturn(players -> Phrase.of(new Effect.Shuffle(players))),
                verb.apply("gain")
                        .then(Amounts.LIFE)
                        .map(amount -> players -> amount.map(life -> new Effect.GainLife(players, life))),
                verb.apply("lose")
                        .then(Amounts.LIFE)
                        .map(amount -> players -> amount.map(life -> new Effect.LoseLife(players, life))),
                verb.apply("sacrifice")
                        .then(sequence(
                                Parser.anyOf(phrase("a", "an").thenReturn(Amount.of(1)), Amounts.NUMBER),
                                Nouns.PERMANENT,
                                Clauses::sacrifice))
                        .optionallyFollowedBy(phrase("of their choice")));
    }

    private static Parser<Phrase<Effect>> onObjects(String verb, Function<Selection.OfObjects, Effect> effect) {
        return opening(verb).then(References.OBJECTS).map(objects -> objects.map(effect));
    }

    private static Amount cardsInHand(Selection.OfPlayers player) {
        return new Amount.Count(new Objects(new PlayerZone.Hand(player), new ObjectFilter.Any()));
    }

    private static Selection.OfObjects inHand(Selection.OfPlayers players, ObjectFilter cards) {
        return new Selection.Every(new Objects(new PlayerZone.Hand(players), cards));
    }

    static Parser<Selection.OfObjects> sentenceNoun() {
        return Nouns.PERMANENT.map(filter -> new Selection.Every(new Objects(Zone.BATTLEFIELD, filter)));
    }

    private static <T> List<T> prepend(T first, List<T> others) {
        return Stream.concat(Stream.of(first), others.stream()).toList();
    }

    /** Several actions of the same players, whose description is read only once, because it can add a target. */
    private static Phrase<List<Effect>> sameSubject(
            Phrase<Selection.OfPlayers> subject, List<Function<Selection.OfPlayers, Phrase<Effect>>> actions) {
        return scope -> {
            var players = subject.in(scope);
            return Phrase.<Effect>all(actions.stream()
                            .map(action -> action.apply(players))
                            .toList())
                    .in(scope);
        };
    }

    private static int signed(char sign, String digits) {
        var value = Integer.parseInt(digits);
        return sign == '-' ? -value : value;
    }

    private static Function<Selection.OfPlayers, Phrase<Effect>> sacrifice(Quantity quantity, ObjectFilter permanents) {
        return players ->
                Phrase.of(new Effect.Sacrifice(players, new Sacrificable.PermanentsOfChoice(quantity, permanents)));
    }

    /** Adds that what the sentence before destroys can't be regenerated. */
    @Rule({"608.2c", "701.19c"})
    private static Phrase<List<Effect>> withoutRegeneration(Phrase<List<Effect>> effects) {
        return scope -> withoutRegeneration(effects.in(scope), scope);
    }

    private static List<Effect> withoutRegeneration(List<Effect> effects, Scope scope) {
        if (effects.size() != 1) {
            throw new UnclearTextException("It is not clear what can't be regenerated");
        }
        var destroyed = destroyed(effects.getFirst());
        if (destroyed instanceof Selection.Subject || destroyed instanceof Selection.This) {
            return List.of(effects.getFirst(), new Effect.CantBeRegenerated(destroyed));
        }
        var they = scope.subject(destroyed);
        return List.of(destroying(effects.getFirst(), they), new Effect.CantBeRegenerated(they));
    }

    /** Returns the effect with what it destroys as a subject, which "they" then refers to. */
    @Rule("608.2c")
    private static Effect destroying(Effect effect, Selection.Subject subject) {
        return switch (effect) {
            case Effect.Destroy _ -> new Effect.Destroy(subject);
            case Effect.May may ->
                new Effect.May(may.player(), List.of(destroying(may.effects().getFirst(), subject)));
            default -> throw new UnclearTextException("Nothing is destroyed that could be regenerated");
        };
    }

    private static Selection.OfObjects destroyed(Effect effect) {
        return switch (effect) {
            case Effect.Destroy destroy -> destroy.objects();
            case Effect.May may
            when may.effects().size() == 1 -> destroyed(may.effects().getFirst());
            default -> throw new UnclearTextException("Nothing is destroyed that could be regenerated");
        };
    }

    /** One amount is the damage itself; several are dealt together. */
    private static Damage damage(List<Damage.To> portions) {
        return portions.size() == 1 ? portions.getFirst() : new Damage.AllOf(portions);
    }

    private static Phrase<List<Damage.To>> alsoTo(Phrase<List<Damage.To>> first, Phrase<Selection> recipient) {
        return scope -> {
            var portions = first.in(scope);
            if (portions.size() != 1) {
                throw new UnclearTextException("It is not clear how much damage the last group is dealt");
            }
            var both = new Selection.Together(List.of(portions.getFirst().recipients(), recipient.in(scope)));
            return List.of(new Damage.To(portions.getFirst().amount(), both));
        };
    }

    private static <T> Phrase<List<T>> concat(List<Phrase<List<T>>> parts) {
        return Phrase.all(parts).map(all -> all.stream().flatMap(List::stream).toList());
    }

    @Rule("118.12a")
    private static Effect unless(Selection.OfPlayers player, Cost cost, List<Effect> effects) {
        return new Effect.If(new Condition.Unless(new Condition.Pays(player, cost)), effects, List.of());
    }
}
