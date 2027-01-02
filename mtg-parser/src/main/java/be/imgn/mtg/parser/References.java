package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Quantity;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** What effects refer to: objects, players and targets. */
@Rule("608.2")
final class References {
    /** The object that has the ability. */
    @Rule("201.5")
    static final Parser<String> THIS = Nouns.THIS;

    /** What an Aura enchants, or the creature that an Equipment equips. */
    @Rule({"303.4b", "301.5a"})
    static final Parser<Selection.OfObjects> ATTACHED = Nouns.ATTACHED;

    static final Parser<Phrase<Selection.OfObjects>> THAT_OBJECT = opening("that")
            .then(phrase("artifact", "card", "creature", "enchantment", "land", "permanent", "spell"))
            .thenReturn(Scope::that);

    static final Parser<Noun> SUBJECTS = Nouns.NOUN;

    static final Parser<TargetKind> TARGET_PLAYER = anyOf(
            phrase("player or planeswalker")
                    .thenReturn(new TargetKind.Either(List.of(
                            new TargetKind.Players(PlayerGroup.ALL),
                            new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.PLANESWALKER))))),
            phrase("player").thenReturn(new TargetKind.Players(PlayerGroup.ALL)),
            phrase("opponent").thenReturn(new TargetKind.Players(PlayerGroup.OPPONENTS)));

    static final Parser<Quantity> TARGET_QUANTITY = anyOf(
            Lists.orList(Amounts.NUMBER)
                    .suchThat(numbers -> numbers.size() > 1, "several numbers")
                    .followedBy(phrase("target"))
                    .map(Quantity.OneOf::new),
            opening("up to").then(Amounts.NUMBER).followedBy(phrase("target")).map(Quantity.UpTo::new),
            Amounts.NUMBER.followedBy(phrase("target")),
            opening("target").thenReturn(Amount.of(1)));

    /** Whose objects, when the words before named a player: "target artifact that player controls". */
    @Rule("109.4")
    static final Parser<Phrase<ObjectFilter>> OF_THAT_PLAYER = phrase("that player controls", "they control")
            .thenReturn(scope -> new ObjectFilter.ControlledBy(scope.thatPlayer()));

    /**
     * One or more target objects. "Of their choice" says that the player whom the words before are about chooses them,
     * and not the controller of the spell or ability.
     */
    @Rule({"101.1", "115.1", "603.3d"})
    static final Parser<Phrase<Selection.OfObjects>> TARGET_OBJECT = sequence(
                    TARGET_QUANTITY, SUBJECTS, (quantity, noun) -> new Targeted(quantity, Phrase.of(noun), false))
            .optionallyFollowedBy(OF_THAT_PLAYER, Targeted::of)
            .optionallyFollowedBy(phrase("of their choice"), (words, _) -> words.chosenByThem())
            .map(words -> scope -> {
                var target = scope.target(new Target(words.quantity(), words.kind(scope)));
                scope.mention((Selection.OfObjects) target);
                return target;
            });

    /** A target that is not the object with the ability: "another target artifact card from your graveyard". */
    @Rule({"109.2", "115.1"})
    static final Parser<Phrase<Selection.OfObjects>> OTHER_TARGET = opening("another target")
            .then(SUBJECTS)
            .map(noun -> scope -> {
                var other = noun.with(new ObjectFilter.Other(new Selection.This()));
                var target = scope.target(new Target(Amount.of(1), other.objects()));
                scope.mention((Selection.OfObjects) target);
                return target;
            });

    static final Parser<Phrase<Selection.OfPlayers>> TARGET_PLAYERS = opening("target")
            .then(TARGET_PLAYER)
            .map(kind -> scope -> {
                var target = scope.target(new Target(Amount.of(1), kind));
                scope.mention((Selection.OfPlayers) target);
                return target;
            });

    @Rule("115.4")
    static final Parser<Phrase<Selection>> ANY_TARGET = phrase("any target")
            .thenReturn(scope -> scope.target(new Target(Amount.of(1), new TargetKind.AnyTarget())));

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
                    phrase("a", "an").thenReturn(Amount.of(1)))
            .flatMap(quantity -> Nouns.NOUN.map(
                    noun -> Phrase.of(new Selection.Chosen(new Selection.You(), quantity, noun.objects()))));

    /** The cards in exile that the abilities of this object put there. */
    @Rule({"607.2a", "607.2b"})
    static final Parser<Selection.OfObjects> EXILED = Parser.<Selection.OfObjects>anyOf(
            opening("all cards exiled with").then(THIS).thenReturn(new Selection.ExiledWith(new Selection.This())),
            opening("the exiled").then(phrase("cards", "card")).thenReturn(new Selection.Exiled()));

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
            EXILED.map(Phrase::of),
            EVERY);

    static final Parser<Phrase<Selection.OfPlayers>> CONTROLLER = anyOf(
            opening("that spell or ability's controller")
                    .<Phrase<Selection.OfPlayers>>thenReturn(
                            scope -> new Selection.ControllerOf(scope.spellOrAbility())),
            opening("its controller")
                    .<Phrase<Selection.OfPlayers>>thenReturn(scope -> new Selection.ControllerOf(scope.it())),
            opening("that")
                    .then(phrase("artifact's", "creature's", "land's", "permanent's", "spell's"))
                    .then(phrase("controller"))
                    .thenReturn(scope -> new Selection.ControllerOf(scope.that())),
            opening("the")
                    .then(phrase("artifact's", "creature's", "land's", "permanent's", "spell's"))
                    .then(phrase("controller"))
                    .thenReturn(scope -> new Selection.ControllerOf(scope.that())));

    /** The opponents who cast a spell earlier in the turn, which can have the name of a card that was found. */
    @Rule({"201.2", "608.2i"})
    static final Parser<Phrase<Selection.OfPlayers>> WHO_CAST = sequence(
            opening("each opponent who cast a").then(Nouns.KIND_OF_SPELL).followedBy(Words.THIS_TURN),
            phrase("with the same name as that card")
                    .<Phrase<ObjectFilter>>thenReturn(
                            scope -> new ObjectFilter.SharesWith(Characteristic.NAME, scope.cards()))
                    .orElse(Phrase.of(new ObjectFilter.Any())),
            (spells, name) -> scope -> new Selection.Who(
                    new EventPattern.SpellCast(
                            Nouns.allOf(List.of(spells, name.in(scope))),
                            new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                    Period.THIS_TURN));

    /** Players in the third person. */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS = anyOf(
            TARGET_PLAYERS,
            WHO_CAST,
            opening("that player").or(opening("the player")).thenReturn(Scope::thatPlayer),
            opening("each player").thenReturn(Phrase.of(new Selection.EachPlayer(PlayerGroup.ALL))),
            opening("each other player").thenReturn(Phrase.of(new Selection.Except(new Selection.You()))),
            opening("each opponent").thenReturn(Phrase.of(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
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

    /** The words of a target: how many, what, and whether the player that the words are about chooses it. */
    private record Targeted(Quantity quantity, Phrase<Noun> noun, boolean isTheirChoice) {
        Targeted of(Phrase<ObjectFilter> whose) {
            return new Targeted(quantity, scope -> noun.in(scope).with(whose.in(scope)), isTheirChoice);
        }

        Targeted chosenByThem() {
            return new Targeted(quantity, noun, true);
        }

        TargetKind kind(Scope scope) {
            var kind = noun.in(scope).targets();
            return isTheirChoice ? new TargetKind.ChosenBy(scope.thatPlayer(), kind) : kind;
        }
    }
}
