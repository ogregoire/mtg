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
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.DamagePortion;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.DiscardMethod;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.EntryStatus;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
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
    static final Parser<Destination> TO = anyOf(
            phrase("to its owner's hand", "to their owners' hands", "to their owner's hand", "to your hand")
                    .thenReturn(new Destination.OwnersZone(Zone.HAND)),
            phrase("to the battlefield tapped").thenReturn(CardClauses.battlefield(EntryStatus.TAPPED)),
            phrase("to the battlefield").thenReturn(CardClauses.battlefield(EntryStatus.UNTAPPED)));

    static final Parser<Phrase<Effect>> MOVES = Parser.anyOf(
            opening("return")
                    .then(phrase("this card from your graveyard to your hand"))
                    .thenReturn(Phrase.of(new Effect.Move(
                            new Selection.Every(new Objects(Zone.GRAVEYARD, ObjectFilter.self())),
                            new Destination.OwnersZone(Zone.HAND)))),
            sequence(
                    opening("return").then(References.OBJECTS),
                    TO,
                    (objects, destination) -> objects.<Effect>map(moved -> new Effect.Move(moved, destination))),
            sequence(
                    opening("put").then(anyOf(References.CHOSEN, References.TARGET_OBJECT)),
                    phrase("onto the battlefield tapped", "onto the battlefield"),
                    (objects, words) -> objects.<Effect>map(moved -> new Effect.Move(
                            moved,
                            CardClauses.battlefield(
                                    words.endsWith("tapped") ? EntryStatus.TAPPED : EntryStatus.UNTAPPED)))),
            opening("exile")
                    .then(References.OBJECTS)
                    .map(objects ->
                            objects.map(moved -> new Effect.Move(moved, new Destination.OwnersZone(Zone.EXILE)))));

    @Rule("401.4")
    static final Parser<Phrase<Effect>> TO_LIBRARY = opening("put")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase(
                    "on top of its owner's library",
                    "on top of their owners' libraries",
                    "on top of their owner's library"))
            .map(objects -> objects.map(moved -> new Effect.Move(moved, Destination.Library.TOP)));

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
    static final Parser<Phrase<Effect>> REGENERATE = onObjects(
            "regenerate",
            objects -> new Effect.Apply(
                    new Continuous.Replace(
                            new EventPattern.Destruction(new ObjectFilter.Among(objects)),
                            new Replacement.Regenerate(),
                            Uses.ONCE),
                    Duration.Fixed.UNTIL_END_OF_TURN));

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
    static final Parser<Phrase<Effect>> CHANGE = sequence(
            References.OBJECTS,
            Changes.CHANGES.followedBy(phrase("until end of turn")),
            (objects, changes) -> objects.map(changed ->
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN)));

    /** A group that is described without "all", as in "Creatures you control get +1/+1 until end of turn". */
    static final Parser<Phrase<Effect>> GROUP_CHANGE = sequence(
            sentenceNoun(),
            Changes.CHANGES.followedBy(phrase("until end of turn")),
            (group, changes) -> Phrase.of(
                    new Effect.Apply(new Continuous.Modify(group, changes), Duration.Fixed.UNTIL_END_OF_TURN)));

    static final Parser<Phrase<Effect>> CANT_BLOCK = References.OBJECTS
            .followedBy(phrase("can't block"))
            .followedBy(Words.THIS_TURN)
            .map(objects -> objects.map(blockers -> new Effect.Apply(
                    new Continuous.CantBlock(new ObjectFilter.Among(blockers), new ObjectFilter.Any()),
                    Duration.Fixed.UNTIL_END_OF_TURN)));

    @Rule({"118.12a", "701.6a"})
    static final Parser<Phrase<Effect>> COUNTER_SPELL = sequence(
            opening("counter").then(References.OBJECTS),
            phrase("unless its controller pays").then(Costs.MANA).optional(),
            (objects, cost) -> objects.map(spell -> {
                var counter = new Effect.CounterSpell(spell);
                return cost.<Effect>map(
                                price -> Effect.Pay.unless(new Selection.ControllerOf(spell), price, List.of(counter)))
                        .orElse(counter);
            }));

    /** What "you" do, or what the controller is told to do, as in "draw a card". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> YOUR_ACTION = playerAction(Words::opening);

    /** What another player does, as in "draws a card". It needs a subject, because it is never about the controller. */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> THEIR_ACTION = Parser.anyOf(
            playerAction(verb -> phrase(verb + "s")),
            phrase("discards")
                    .then(CardClauses.FOUND)
                    .map(cards -> players -> cards.map(discarded -> new Effect.DiscardCards(players, discarded))),
            phrase("discards all cards of that color")
                    .thenReturn(players -> Phrase.of(new Effect.DiscardCards(
                            players, inHand(players, new ObjectFilter.OfChosen(Characteristic.COLOR))))),
            phrase("reveals their hand").thenReturn(players -> scope -> {
                scope.mention(new Selection.Found());
                return new Effect.Reveal(inHand(players, new ObjectFilter.Any()));
            }),
            phrase("skips their next combat phase")
                    .thenReturn(players -> Phrase.of(new Effect.SkipPhase(players, Phase.COMBAT))));

    @Rule("120.1")
    static final Parser<Phrase<DamagePortion>> PORTION = sequence(
            Amounts.NUMBER.followedBy(phrase("damage to")),
            References.RECIPIENT,
            (amount, recipient) -> recipient.map(dealtTo -> new DamagePortion(amount, dealtTo)));

    /** More groups that are dealt the same damage. What comes after "and" can also begin another clause. */
    static final Parser<Phrase<Selection>> OTHER_RECIPIENT = Parser.<Phrase<Selection>>anyOf(
                    References.EVERY.map(objects -> objects.map(all -> all)),
                    References.PLAYERS.map(players -> players.map(all -> all)))
            .notFollowedBy(anyOf(THEIR_ACTION, YOUR_ACTION, Changes.CHANGES), "the rest of another clause");

    static final Parser<Phrase<List<DamagePortion>>> PORTIONS = PORTION.<Phrase<List<DamagePortion>>>map(
                    portion -> portion.map(List::of))
            .optionallyFollowedBy(
                    phrase("and")
                            .then(Parser.<UnaryOperator<Phrase<List<DamagePortion>>>>anyOf(
                                    PORTION.map(other -> first -> concat(List.of(first, other.map(List::of)))),
                                    OTHER_RECIPIENT.map(other -> first -> alsoTo(first, other)))),
                    (first, more) -> more.apply(first));

    @Rule("120.1")
    static final Parser<Phrase<Effect>> DAMAGE = Parser.anyOf(
            sequence(
                    References.OBJECTS.followedBy(phrase("deals")),
                    Amounts.NUMBER.followedBy(phrase("damage divided as you choose among any number of targets")),
                    (source, total) -> scope -> new Effect.DealDividedDamage(
                            source.in(scope),
                            total,
                            scope.target(new TargetSpec(new Quantity.AnyNumber(), new TargetKind.AnyTarget())))),
            sequence(
                    References.OBJECTS.followedBy(phrase("deals")),
                    PORTIONS,
                    (source, portions) -> scope -> new Effect.DealDamage(source.in(scope), portions.in(scope))),
            sequence(
                    References.OBJECTS.followedBy(phrase("deals damage")),
                    phrase("equal to the sacrificed creature's power to")
                            .thenReturn(new Amount.StatOf(Stat.POWER, new Selection.Sacrificed())),
                    References.RECIPIENT,
                    (source, amount, recipient) ->
                            scope -> new Effect.DealDamage(source.in(scope), amount, recipient.in(scope))),
            sequence(
                    References.OBJECTS.followedBy(phrase("deals damage to")),
                    References.RECIPIENT,
                    Amounts.EQUAL_TO,
                    (source, recipient, amount) -> scope -> {
                        var dealer = source.in(scope);
                        var dealtTo = recipient.in(scope);
                        return new Effect.DealDamage(dealer, amount.in(scope), dealtTo);
                    }));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> CHOOSE_COLOR = opening("choose a color")
            .thenReturn(Phrase.of(new Effect.ChooseValue(new Selection.You(), Characteristic.COLOR)));

    @Rule({"105.3", "608.2d"})
    static final Parser<Phrase<List<Effect>>> BECOMES_CHOSEN_COLOR = References.OBJECTS
            .followedBy(phrase("becomes the color of your choice until end of turn"))
            .map(objects -> objects.map(changed -> List.of(
                    new Effect.ChooseValue(new Selection.You(), Characteristic.COLOR),
                    new Effect.Apply(
                            new Continuous.Modify(changed, List.of(new Modification.SetChosenColor())),
                            Duration.Fixed.UNTIL_END_OF_TURN))));

    @Rule({"611.2a", "612.2"})
    static final Parser<Phrase<List<Effect>>> CHANGE_TEXT = opening("change the text of")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("by replacing all instances of one color word with another"
                    + " or one basic land type with another"))
            .map(objects -> objects.map(changed -> List.of(
                    new Effect.ChooseWords(new Selection.You(), Set.of(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)),
                    new Effect.Apply(
                            new Continuous.Modify(changed, List.of(new Modification.ReplaceChosenWord())),
                            Duration.Fixed.INDEFINITE))));

    static final Parser<Phrase<Effect>> SACRIFICE_ALL = opening("sacrifice all")
            .then(Nouns.PERMANENT)
            .map(filter -> Phrase.of(new Effect.Sacrifice(
                    new Selection.You(),
                    new Quantity.Exactly(new Amount.Count(new Objects(Zone.BATTLEFIELD, filter))),
                    filter)));

    @Rule("500.8")
    static final Parser<Phrase<List<Effect>>> PHASES = opening("after this main phase")
            .followedBy(",")
            .followedBy(phrase("there is an additional combat phase followed by an additional main phase"))
            .thenReturn(Phrase.of(List.of(new Effect.AddPhases(List.of(Phase.COMBAT, Phase.POSTCOMBAT_MAIN)))));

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

    static final Parser<Phrase<List<Effect>>> PLAYER_ACTIONS = anyOf(
            sequence(References.PLAYERS, actions(THEIR_ACTION), Clauses::sameSubject),
            sequence(References.YOU, actions(YOUR_ACTION), Clauses::sameSubject),
            YOUR_ACTION.map(action -> action.apply(new Selection.You()).map(List::of)));

    static final Parser<Phrase<Effect>> SACRIFICE_OBJECT = opening("sacrifice")
            .then(anyOf(References.THIS_OBJECT, phrase("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it)))
            .map(object -> object.map(sacrificed -> new Effect.Sacrifice(
                    new Selection.You(), Quantity.exactly(1), new ObjectFilter.Among(sacrificed))));

    static final Parser<Phrase<List<Effect>>> SIMPLE = anyOf(
            Parser.anyOf(
                            onObjects("destroy", Effect.Destroy::new),
                            onObjects("tap", Effect.Tap::new),
                            onObjects("untap", Effect.Untap::new),
                            opening("untap")
                                    .then(References.CHOSEN)
                                    .map(objects -> objects.<Effect>map(Effect.Untap::new)),
                            COUNTER_SPELL,
                            onObjects("change the target of", Effect.ChangeTarget::new),
                            REGENERATE,
                            MOVES,
                            TO_LIBRARY,
                            COUNTERS,
                            SACRIFICE_OBJECT,
                            CardClauses.SEARCH,
                            CardClauses.FOUND_CARDS,
                            CardClauses.SHOW,
                            CardClauses.PUT_BACK,
                            CardClauses.CHOOSE_CARD,
                            TAP_OR_UNTAP,
                            DamageClauses.PREVENTION,
                            CHOOSE_COLOR,
                            SACRIFICE_ALL,
                            CREATE_TOKENS,
                            DAMAGE,
                            CHANGE,
                            CANT_BLOCK,
                            GROUP_CHANGE)
                    .map(effect -> effect.map(List::of)),
            ManaClauses.ADD.map(Phrase::of),
            ManaClauses.ADDITIONAL,
            PHASES,
            CardClauses.SORT_CARDS,
            DamageClauses.PREVENT_FROM_SOURCE,
            DamageClauses.REDIRECT,
            BECOMES_CHOSEN_COLOR,
            CardClauses.REPLACE_HAND,
            CHANGE_TEXT,
            DRAW_DIFFERENCE,
            PLAYER_ACTIONS);

    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> MAY = anyOf(
            CardClauses.MAY_PUT_FROM_HAND,
            opening("you may")
                    .then(SIMPLE)
                    .map(effects -> effects.map(all -> List.of(new Effect.May(new Selection.You(), all)))),
            sequence(References.PLAYERS.followedBy(phrase("may")), YOUR_ACTION, (subject, action) -> scope -> {
                var player = subject.in(scope);
                return List.of(
                        new Effect.May(player, List.of(action.apply(player).in(scope))));
            }));

    /** A cost, with the verb that an effect uses for it. */
    static final Parser<Phrase<Cost>> PAYMENT = anyOf(
            phrase("pay").then(Costs.MANA).map(Phrase::of),
            Costs.ACTION.map(component -> component.map(part -> new Cost(List.of(part)))));

    @Rule("118.12a")
    static final Parser<Phrase<List<Effect>>> UNLESS_YOU =
            sequence(SIMPLE.followedBy(phrase("unless you")), PAYMENT, (effects, cost) -> scope -> {
                var otherwise = effects.in(scope);
                return List.of(Effect.Pay.unless(new Selection.You(), cost.in(scope), otherwise));
            });

    /** The moment at which a delayed triggered ability does something. */
    @Rule({"511.2", "513.1", "603.7a"})
    static final Parser<TurnPart> LATER = anyOf(
            phrase("at end of combat").thenReturn(TurnPart.END_OF_COMBAT),
            phrase("at the beginning of the next end step").thenReturn(TurnPart.END));

    static final Parser<Phrase<List<Effect>>> DELAYED = sequence(SIMPLE, LATER, (effects, part) -> scope -> {
        var delayed = effects.in(scope.later());
        return List.of(new Effect.Delay(
                new Ability.Triggered(
                        new EventPattern.TurnPartBegins(part, new Selection.Each(PlayerGroup.ALL)),
                        new Condition.Always(),
                        new Instructions.Plain(List.of(), delayed)),
                Uses.ONCE));
    });

    static final Parser<Phrase<List<Effect>>> CLAUSE = anyOf(MAY, UNLESS_YOU, DELAYED, SIMPLE);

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
                return List.of(new Effect.Pay(new Selection.You(), price, effects.in(scope), List.of()));
            });

    /** Permanents become creatures, and keep their other types. */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<Phrase<List<Effect>>> ANIMATION = sequence(
            References.EVERY.followedBy(phrase("become")),
            Changes.CREATURE.followedBy(phrase("until end of turn")).followedBy("."),
            phrase("They're still").then(Nouns.TYPE).followedBy("."),
            (objects, changes, _) -> objects.map(changed -> List.of(
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN))));

    /** A sentence that changes the meaning of the destruction before it. */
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
                            ManaClauses.INSTEAD,
                            CardClauses.DEPENDING_ON_TYPE,
                            CardClauses.NAME_AND_REVEAL,
                            Processes.COIN_FLIPS,
                            Processes.AUCTION,
                            SENTENCE),
                    NO_REGENERATION.optional(),
                    (effects, restriction) ->
                            restriction.isEmpty() ? effects : effects.map(Clauses::withoutRegeneration))
            .atLeastOnce()
            .map(Clauses::concat);

    private Clauses() {}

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
                        .map(amount -> players -> Phrase.of(new Effect.Discard(players, amount, DiscardMethod.CHOICE))),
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
                                Parser.anyOf(
                                        phrase("a", "an").thenReturn(Quantity.exactly(1)),
                                        Amounts.NUMBER.map(Quantity.Exactly::new)),
                                Nouns.PERMANENT,
                                Clauses::sacrifice))
                        .optionallyFollowedBy(phrase("of their choice")));
    }

    private static Parser<Phrase<Effect>> onObjects(String verb, Function<Selection.OfObjects, Effect> effect) {
        return opening(verb).then(References.OBJECTS).map(objects -> objects.map(effect));
    }

    private static Amount cardsInHand(Selection.OfPlayers player) {
        return new Amount.Count(new Objects(Zone.HAND, new ObjectFilter.OwnedBy(player)));
    }

    private static Selection.OfObjects inHand(Selection.OfPlayers players, ObjectFilter cards) {
        return new Selection.Every(
                new Objects(Zone.HAND, Nouns.allOf(List.of(new ObjectFilter.OwnedBy(players), cards))));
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
        return players -> Phrase.of(new Effect.Sacrifice(players, quantity, permanents));
    }

    private static List<Effect> withoutRegeneration(List<Effect> effects) {
        if (effects.size() != 1) {
            throw new UnclearTextException("It is not clear what can't be regenerated");
        }
        return List.of(
                switch (effects.getFirst()) {
                    case Effect.Destroy destroy -> new Effect.Destroy(destroy.objects(), false);
                    case Effect.May may -> new Effect.May(may.player(), withoutRegeneration(may.effects()));
                    default -> throw new UnclearTextException("Nothing is destroyed that could be regenerated");
                });
    }

    private static Phrase<List<DamagePortion>> alsoTo(Phrase<List<DamagePortion>> first, Phrase<Selection> recipient) {
        return scope -> {
            var portions = first.in(scope);
            var other = new DamagePortion(portions.getFirst().amount(), recipient.in(scope));
            return Stream.concat(portions.stream(), Stream.of(other)).toList();
        };
    }

    private static <T> Phrase<List<T>> concat(List<Phrase<List<T>>> parts) {
        return Phrase.all(parts).map(all -> all.stream().flatMap(List::stream).toList());
    }
}
