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
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What spells and abilities do as they resolve. */
@Rule("608.2c")
final class Clauses {
    static final Parser<String> THIS_TURN = phrase("this turn");

    static final Parser<Destination> TO = anyOf(
            phrase("to its owner's hand", "to their owners' hands", "to their owner's hand", "to your hand")
                    .thenReturn(new Destination.OwnersZone(Zone.HAND)),
            phrase("to the battlefield tapped").thenReturn(battlefield(EntryStatus.TAPPED)),
            phrase("to the battlefield").thenReturn(battlefield(EntryStatus.UNTAPPED)));

    static final Parser<Phrase<Effect>> MOVES = Parser.anyOf(
            sequence(
                    opening("return").then(References.OBJECTS),
                    TO,
                    (objects, destination) -> objects.<Effect>map(moved -> new Effect.Move(moved, destination))),
            sequence(
                    opening("put").then(anyOf(References.CHOSEN, References.TARGET_OBJECT)),
                    phrase("onto the battlefield tapped", "onto the battlefield"),
                    (objects, words) -> objects.<Effect>map(moved -> new Effect.Move(
                            moved, battlefield(words.endsWith("tapped") ? EntryStatus.TAPPED : EntryStatus.UNTAPPED)))),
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

    @Rule("701.23a")
    static final Parser<Phrase<Selection.OfPlayers>> LIBRARIES = Parser.<Phrase<Selection.OfPlayers>>anyOf(
            phrase("your library").thenReturn(Phrase.of(new Selection.You())),
            opening("target")
                    .then(Parser.anyOf(
                            phrase("opponent's").thenReturn(PlayerGroup.OPPONENTS),
                            phrase("player's").thenReturn(PlayerGroup.ALL)))
                    .followedBy(phrase("library"))
                    .map(group -> scope -> {
                        var owner = scope.target(new TargetSpec(Quantity.exactly(1), new TargetKind.OnePlayer(group)));
                        scope.mention((Selection.OfPlayers) owner);
                        return owner;
                    }));

    static final Parser<Phrase<Effect>> SEARCH = sequence(
            opening("search").then(LIBRARIES).followedBy(phrase("for")),
            Parser.<Quantity>anyOf(
                    phrase("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new),
                    phrase("a", "an").thenReturn(Quantity.exactly(1))),
            Nouns.CARD,
            (libraries, quantity, cards) -> scope -> {
                var searched = libraries.in(scope);
                scope.mention(new Selection.Found());
                return new Effect.Search(new Selection.You(), searched, quantity, cards);
            });

    static final Parser<Phrase<Selection.OfObjects>> FOUND =
            phrase("that card", "those cards", "it", "them").thenReturn(Scope::found);

    /** What happens to the cards that a search found. */
    static final Parser<Phrase<Effect>> FOUND_CARDS = anyOf(
            opening("reveal").then(FOUND).map(cards -> cards.map(Effect.Reveal::new)),
            sequence(
                    opening("put").then(FOUND),
                    Parser.anyOf(
                            phrase("into your hand").thenReturn(new Destination.OwnersZone(Zone.HAND)),
                            phrase("onto the battlefield tapped").thenReturn(battlefield(EntryStatus.TAPPED)),
                            phrase("onto the battlefield under your control", "onto the battlefield")
                                    .thenReturn(battlefield(EntryStatus.UNTAPPED))),
                    (cards, destination) -> cards.map(moved -> new Effect.Move(moved, destination))));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> TAP_OR_UNTAP = onObjects(
            "tap or untap",
            objects -> new Effect.ChooseOne(
                    new Selection.You(),
                    List.of(List.of(new Effect.Tap(objects)), List.of(new Effect.Untap(objects)))));

    @Rule("615.1a")
    static final Parser<Phrase<Effect>> PREVENTION = opening("prevent")
            .then(anyOf(
                    sequence(
                            phrase("the next").then(Amounts.NUMBER).followedBy(phrase("damage that would be dealt to")),
                            References.ANY_TARGET.followedBy(THIS_TURN),
                            (amount, target) -> target.map(protectedTarget -> preventing(
                                    dealtTo((Selection.Target) protectedTarget),
                                    new Replacement.PreventNextDamage(amount)))),
                    phrase("all combat damage that would be dealt this turn")
                            .thenReturn(Phrase.of(
                                    preventing(dealtToAnything(DamageKind.COMBAT), new Replacement.PreventDamage()))),
                    phrase("all damage that would be dealt this turn to")
                            .then(References.OBJECTS)
                            .map(objects -> objects.map(recipients -> preventing(
                                    new EventPattern.DamageToObject(
                                            new ObjectFilter.Any(), new ObjectFilter.Among(recipients), DamageKind.ANY),
                                    new Replacement.PreventDamage())))));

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
            .followedBy(THIS_TURN)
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

    @Rule("106.4")
    static final Parser<List<Effect>> ADD_MANA = opening("add")
            .then(anyOf(
                    phrase("one mana of any color")
                            .thenReturn(List.of(mana(
                                    1,
                                    Set.of(
                                            ManaType.WHITE,
                                            ManaType.BLUE,
                                            ManaType.BLACK,
                                            ManaType.RED,
                                            ManaType.GREEN)))),
                    sequence(
                            Symbols.MANA,
                            anyOf(
                                            string(",").then(Symbols.MANA),
                                            phrase("or").then(Symbols.MANA),
                                            string(",").then(phrase("or")).then(Symbols.MANA))
                                    .atLeastOnce(),
                            (first, others) -> List.of(mana(
                                    1,
                                    Stream.concat(Stream.of(first), others.stream())
                                            .collect(Collectors.toSet())))),
                    Symbols.MANA.atLeastOnce().map(Clauses::fixedMana)));

    /** What players do, in the imperative or in the third person. */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> PLAYER_ACTION = Parser.anyOf(
            phrase("draws", "draw", "Draw")
                    .then(Amounts.CARDS)
                    .map(amount -> players -> Phrase.of(new Effect.Draw(players, amount))),
            phrase("discards", "discard", "Discard")
                    .then(Amounts.CARDS)
                    .map(amount -> players -> Phrase.of(new Effect.Discard(players, amount, DiscardMethod.CHOICE))),
            phrase("mills", "mill", "Mill")
                    .then(Amounts.CARDS)
                    .map(amount -> players -> Phrase.of(new Effect.Mill(players, amount))),
            phrase("shuffles", "shuffle", "Shuffle").thenReturn(players -> Phrase.of(new Effect.Shuffle(players))),
            phrase("gains", "gain", "Gain")
                    .then(Amounts.LIFE)
                    .map(amount -> players -> amount.map(life -> new Effect.GainLife(players, life))),
            phrase("loses", "lose", "Lose")
                    .then(Amounts.LIFE)
                    .map(amount -> players -> amount.map(life -> new Effect.LoseLife(players, life))),
            phrase("sacrifices", "sacrifice", "Sacrifice")
                    .then(sequence(
                            Parser.anyOf(
                                    phrase("a", "an").thenReturn(Quantity.exactly(1)),
                                    Amounts.NUMBER.map(Quantity.Exactly::new)),
                            Nouns.PERMANENT,
                            Clauses::sacrifice))
                    .optionallyFollowedBy(phrase("of their choice")));

    @Rule("120.1")
    static final Parser<Phrase<DamagePortion>> PORTION = sequence(
            Amounts.NUMBER.followedBy(phrase("damage to")),
            References.RECIPIENT,
            (amount, recipient) -> recipient.map(dealtTo -> new DamagePortion(amount, dealtTo)));

    /** More groups that are dealt the same damage. What comes after "and" can also begin another clause. */
    static final Parser<Phrase<Selection>> OTHER_RECIPIENT = Parser.<Phrase<Selection>>anyOf(
                    References.EVERY.map(objects -> objects.map(all -> all)),
                    References.PLAYERS.map(players -> players.map(all -> all)))
            .notFollowedBy(anyOf(PLAYER_ACTION, Changes.CHANGES), "the rest of another clause");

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
                    PORTIONS,
                    (source, portions) -> scope -> new Effect.DealDamage(source.in(scope), portions.in(scope))),
            sequence(
                    References.OBJECTS.followedBy(phrase("deals damage to")),
                    References.RECIPIENT,
                    Amounts.EQUAL_TO,
                    (source, recipient, amount) -> scope -> {
                        var dealer = source.in(scope);
                        var dealtTo = recipient.in(scope);
                        return new Effect.DealDamage(dealer, amount.in(scope), dealtTo);
                    }));

    static final Parser<Phrase<List<Effect>>> PLAYER_ACTIONS = anyOf(
            sequence(
                    anyOf(References.PLAYERS, References.YOU),
                    sequence(PLAYER_ACTION, phrase("and").then(PLAYER_ACTION).zeroOrMore(), Clauses::prepend),
                    Clauses::sameSubject),
            PLAYER_ACTION.map(action -> action.apply(new Selection.You()).map(List::of)));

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
                            REGENERATE,
                            MOVES,
                            TO_LIBRARY,
                            COUNTERS,
                            SACRIFICE_OBJECT,
                            SEARCH,
                            FOUND_CARDS,
                            TAP_OR_UNTAP,
                            PREVENTION,
                            CREATE_TOKENS,
                            DAMAGE,
                            CHANGE,
                            CANT_BLOCK,
                            GROUP_CHANGE)
                    .map(effect -> effect.map(List::of)),
            ADD_MANA.map(Phrase::of),
            PLAYER_ACTIONS);

    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> MAY = anyOf(
            opening("you may")
                    .then(SIMPLE)
                    .map(effects -> effects.map(all -> List.of(new Effect.May(new Selection.You(), all)))),
            sequence(References.PLAYERS.followedBy(phrase("may")), PLAYER_ACTION, (subject, action) -> scope -> {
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

    /** A sentence that changes the meaning of the destruction before it. */
    @Rule({"608.2c", "701.19c"})
    static final Parser<String> NO_REGENERATION = phrase(
                    "It", "They", "That creature", "The creature", "A creature destroyed this way")
            .followedBy(phrase("can't be regenerated"))
            .followedBy(".");

    /** Everything that a spell or ability does. */
    static final Parser<Phrase<List<Effect>>> EFFECTS = sequence(
                    anyOf(IF_PAID, SENTENCE),
                    NO_REGENERATION.optional(),
                    (effects, restriction) ->
                            restriction.isEmpty() ? effects : effects.map(Clauses::withoutRegeneration))
            .atLeastOnce()
            .map(Clauses::concat);

    private Clauses() {}

    private static Parser<Phrase<Effect>> onObjects(String verb, Function<Selection.OfObjects, Effect> effect) {
        return opening(verb).then(References.OBJECTS).map(objects -> objects.map(effect));
    }

    @Rule("120.1")
    static EventPattern dealtToAnything(DamageKind kind) {
        return new EventPattern.AnyOf(List.of(
                new EventPattern.DamageToObject(new ObjectFilter.Any(), new ObjectFilter.Any(), kind),
                new EventPattern.DamageToPlayer(new ObjectFilter.Any(), new Selection.Each(PlayerGroup.ALL), kind)));
    }

    /** Damage to a target that can be an object or a player. */
    @Rule("115.4")
    private static EventPattern dealtTo(Selection.Target target) {
        return new EventPattern.AnyOf(List.of(
                new EventPattern.DamageToObject(new ObjectFilter.Any(), new ObjectFilter.Among(target), DamageKind.ANY),
                new EventPattern.DamageToPlayer(new ObjectFilter.Any(), target, DamageKind.ANY)));
    }

    private static Effect preventing(EventPattern damage, Replacement prevention) {
        return new Effect.Apply(
                new Continuous.Replace(damage, prevention, Uses.ALWAYS), Duration.Fixed.UNTIL_END_OF_TURN);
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

    private static Destination battlefield(EntryStatus status) {
        return new Destination.Battlefield(new Selection.You(), status);
    }

    private static int signed(char sign, String digits) {
        var value = Integer.parseInt(digits);
        return sign == '-' ? -value : value;
    }

    private static Effect mana(int amount, Set<ManaType> types) {
        return new Effect.AddMana(new Selection.You(), Amount.of(amount), types);
    }

    private static List<Effect> fixedMana(List<ManaType> symbols) {
        return symbols.stream()
                .distinct()
                .map(type -> mana((int) symbols.stream().filter(type::equals).count(), Set.of(type)))
                .toList();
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
