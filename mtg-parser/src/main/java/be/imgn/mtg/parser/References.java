package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** What effects refer to: objects, players and targets. */
@Rule("608.2")
final class References {
    /** The object that has the ability. */
    @Rule("201.5")
    static final Parser<String> THIS = anyOf(
            string("~"),
            opening("this").then(phrase("artifact", "Aura", "creature", "enchantment", "land", "permanent", "spell")));

    @Rule({"303.4b", "301.5a"})
    static final Parser<Selection.OfObjects> ATTACHED = anyOf(opening("enchanted"), opening("equipped"))
            .then(phrase("artifact", "creature", "enchantment", "land", "permanent"))
            .thenReturn(new Selection.Attached());

    static final Parser<Phrase<Selection.OfObjects>> THAT_OBJECT = opening("that")
            .then(phrase("artifact", "card", "creature", "enchantment", "land", "permanent"))
            .thenReturn(Scope::that);

    static final Parser<Noun> SUBJECTS = Nouns.NOUN;

    static final Parser<TargetKind> TARGET_PLAYER = anyOf(
            phrase("player or planeswalker")
                    .thenReturn(new TargetKind.Either(List.of(
                            new TargetKind.OnePlayer(PlayerGroup.ALL),
                            new TargetKind.OneObject(
                                    new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.PLANESWALKER)))))),
            phrase("player").thenReturn(new TargetKind.OnePlayer(PlayerGroup.ALL)),
            phrase("opponent").thenReturn(new TargetKind.OnePlayer(PlayerGroup.OPPONENTS)));

    static final Parser<Quantity> TARGET_QUANTITY = anyOf(
            opening("up to").then(Amounts.NUMBER).followedBy(phrase("target")).map(Quantity.UpTo::new),
            Amounts.NUMBER.followedBy(phrase("target")).map(Quantity.Exactly::new),
            opening("target").thenReturn(Quantity.exactly(1)));

    /** One or more target objects. */
    @Rule("115.1")
    static final Parser<Phrase<Selection.OfObjects>> TARGET_OBJECT =
            sequence(TARGET_QUANTITY, SUBJECTS, (quantity, noun) -> scope -> {
                var target = scope.target(new TargetSpec(quantity, new TargetKind.OneObject(noun.objects())));
                scope.mention((Selection.OfObjects) target);
                return target;
            });

    static final Parser<Phrase<Selection.OfPlayers>> TARGET_PLAYERS = opening("target")
            .then(TARGET_PLAYER)
            .map(kind -> scope -> {
                var target = scope.target(new TargetSpec(Quantity.exactly(1), kind));
                scope.mention((Selection.OfPlayers) target);
                return target;
            });

    @Rule("115.4")
    static final Parser<Phrase<Selection>> ANY_TARGET = phrase("any target")
            .thenReturn(scope -> scope.target(new TargetSpec(Quantity.exactly(1), new TargetKind.AnyTarget())));

    static final Parser<Phrase<Selection.OfObjects>> THIS_OBJECT = THIS.thenReturn(scope -> {
        scope.mention(new Selection.This());
        return new Selection.This();
    });

    static final Parser<Phrase<Selection.OfObjects>> EVERY = opening("all")
            .or(opening("each"))
            .then(SUBJECTS)
            .map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    /** Objects that the player chooses only as the effect is applied, because nothing calls them targets. */
    @Rule({"115.10a", "608.2d"})
    static final Parser<Phrase<Selection.OfObjects>> CHOSEN = Parser.<Quantity>anyOf(
                    phrase("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new),
                    phrase("a", "an").thenReturn(Quantity.exactly(1)))
            .flatMap(quantity -> Nouns.NOUN.map(
                    noun -> Phrase.of(new Selection.Chosen(new Selection.You(), quantity, noun.objects()))));

    /** Any object or group of objects that an effect can act on. */
    static final Parser<Phrase<Selection.OfObjects>> OBJECTS = anyOf(
            TARGET_OBJECT,
            THIS_OBJECT,
            ATTACHED.map(attached -> scope -> {
                scope.mention(attached);
                return attached;
            }),
            THAT_OBJECT,
            opening("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it),
            EVERY);

    static final Parser<Phrase<Selection.OfPlayers>> CONTROLLER = anyOf(
            opening("its controller")
                    .<Phrase<Selection.OfPlayers>>thenReturn(scope -> new Selection.ControllerOf(scope.it())),
            opening("that")
                    .then(phrase("creature's", "land's", "permanent's", "spell's"))
                    .then(phrase("controller"))
                    .thenReturn(scope -> new Selection.ControllerOf(scope.that())));

    /** Players in the third person. */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS = anyOf(
            TARGET_PLAYERS,
            opening("that player").thenReturn(Scope::thatPlayer),
            opening("each player").thenReturn(Phrase.of(new Selection.Each(PlayerGroup.ALL))),
            opening("each other player").thenReturn(Phrase.of(new Selection.Except(new Selection.You()))),
            opening("each opponent").thenReturn(Phrase.of(new Selection.Each(PlayerGroup.OPPONENTS))),
            CONTROLLER);

    @Rule("109.5")
    static final Parser<Phrase<Selection.OfPlayers>> YOU = opening("you").thenReturn(Phrase.of(new Selection.You()));

    /** What damage can be dealt to. */
    @Rule("120.1")
    static final Parser<Phrase<Selection>> RECIPIENT = anyOf(
            ANY_TARGET,
            PLAYERS.map(References::widen),
            phrase("you").thenReturn(Phrase.of(new Selection.You())),
            OBJECTS.map(References::widen));

    private References() {}

    private static Phrase<Selection> widen(Phrase<? extends Selection> phrase) {
        return phrase::in;
    }
}
