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
import java.util.function.Function;

/** What effects refer to: objects, players and targets. */
@Rule("608.2")
final class References {
    /** The object that has the ability. */
    @Rule("201.5")
    static final Parser<String> THIS = Nouns.THIS;

    /** What an Aura enchants, or the creature that an Equipment equips. */
    @Rule({"303.4b", "301.5a"})
    static final Parser<Selection.OfObjects> ATTACHED = Nouns.ATTACHED;

    /** The noun of an object that the words before mentioned, after "that". */
    static final Parser<Phrase<Selection.OfObjects>> THAT_ONE = phrase(
                    "artifact", "card", "creature", "enchantment", "land", "permanent", "spell")
            .thenReturn(Scope::that);

    static final Parser<Phrase<Selection.OfObjects>> THAT_OBJECT =
            opening("that").then(THAT_ONE);

    static final Parser<Noun> SUBJECTS = Nouns.NOUN;

    /** Who can be the target, after "target". */
    static final Parser<TargetKind> TARGET_PLAYER = anyOf(
            phrase("player")
                    .then(phrase("or planeswalker")
                            .<TargetKind>thenReturn(new TargetKind.Either(List.of(
                                    new TargetKind.Players(PlayerGroup.ALL),
                                    new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.PLANESWALKER)))))
                            .orElse(new TargetKind.Players(PlayerGroup.ALL))),
            phrase("opponent").thenReturn(new TargetKind.Players(PlayerGroup.OPPONENTS)));

    /** How many targets, when the text says more than the word "target": "two target", "up to one target". */
    static final Parser<Quantity> SEVERAL_TARGETS = anyOf(
            Lists.orList(Amounts.NUMBER)
                    .followedBy(phrase("target"))
                    .map(numbers -> numbers.size() == 1 ? numbers.getFirst() : new Quantity.OneOf(numbers)),
            opening("up to").then(Amounts.NUMBER).followedBy(phrase("target")).map(Quantity.UpTo::new));

    static final Parser<Quantity> TARGET_QUANTITY =
            anyOf(SEVERAL_TARGETS, opening("target").thenReturn(Amount.of(1)));

    /** Whose objects, when the words before named a player: "target artifact that player controls". */
    @Rule("109.4")
    static final Parser<Phrase<ObjectFilter>> OF_THAT_PLAYER = phrase("that player controls", "they control")
            .thenReturn(scope -> new ObjectFilter.ControlledBy(scope.thatPlayer()));

    /**
     * What the targets are, after the words that say how many. "Of their choice" says that the player whom the words
     * before are about chooses them, and not the controller of the spell or ability.
     */
    @Rule({"101.1", "115.1", "603.3d"})
    static final Parser<Function<Quantity, Phrase<Selection.OfObjects>>> TARGETED = SUBJECTS.map(
                    noun -> new Targeted(Phrase.of(noun), false))
            .optionallyFollowedBy(OF_THAT_PLAYER, Targeted::of)
            .optionallyFollowedBy(phrase("of their choice"), (words, _) -> words.chosenByThem())
            .map(words -> quantity -> scope -> {
                var target = scope.target(new Target(quantity, words.kind(scope)));
                scope.mention((Selection.OfObjects) target);
                return target;
            });

    static final Parser<Phrase<Selection.OfObjects>> SEVERAL_TARGET_OBJECTS =
            sequence(SEVERAL_TARGETS, TARGETED, (quantity, targeted) -> targeted.apply(quantity));

    /** One target object, after "target". */
    static final Parser<Phrase<Selection.OfObjects>> ONE_TARGET_OBJECT =
            TARGETED.map(targeted -> targeted.apply(Amount.of(1)));

    /** One or more target objects. */
    @Rule("115.1")
    static final Parser<Phrase<Selection.OfObjects>> TARGET_OBJECT =
            anyOf(SEVERAL_TARGET_OBJECTS, opening("target").then(ONE_TARGET_OBJECT));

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

    /** One target player, after "target". */
    static final Parser<Phrase<Selection.OfPlayers>> ONE_TARGET_PLAYER = TARGET_PLAYER.map(kind -> scope -> {
        var target = scope.target(new Target(Amount.of(1), kind));
        scope.mention((Selection.OfPlayers) target);
        return target;
    });

    static final Parser<Phrase<Selection.OfPlayers>> TARGET_PLAYERS =
            opening("target").then(ONE_TARGET_PLAYER);

    @Rule("115.4")
    static final Parser<Phrase<Selection>> ANY_TARGET = phrase("any target")
            .thenReturn(scope -> scope.target(new Target(Amount.of(1), new TargetKind.AnyTarget())));

    static final Parser<Phrase<Selection.OfObjects>> THIS_OBJECT = THIS.thenReturn(scope -> {
        scope.mention(new Selection.This());
        return new Selection.This();
    });

    /** Every object of a kind, after "all" or "each". */
    static final Parser<Phrase<Selection.OfObjects>> EVERY_ONE =
            SUBJECTS.map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    static final Parser<Phrase<Selection.OfObjects>> EVERY =
            opening("all").or(opening("each")).then(EVERY_ONE);

    /** Objects that the player chooses only as the effect is applied, because nothing calls them targets. */
    @Rule({"115.10a", "608.2d"})
    static final Parser<Phrase<Selection.OfObjects>> CHOSEN = sequence(
            Parser.<Quantity>anyOf(
                    phrase("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new),
                    Words.ARTICLE.thenReturn(Amount.of(1))),
            Nouns.NOUN,
            (quantity, noun) -> Phrase.of(new Selection.Chosen(new Selection.You(), quantity, noun.objects())));

    /** The cards in exile that the abilities of this object put there, after "all". */
    @Rule({"607.2a", "607.2b"})
    static final Parser<Selection.OfObjects> EXILED_WITH_THIS =
            phrase("cards exiled with").then(THIS).thenReturn(new Selection.ExiledWith(new Selection.This()));

    /** The cards that the words before exiled, after "the". */
    @Rule("607.2a")
    static final Parser<Selection.OfObjects> THE_EXILED =
            phrase("exiled").then(Nouns.CARD_WORD).thenReturn(new Selection.Exiled());

    /** The cards in exile that the abilities of this object put there. */
    @Rule({"607.2a", "607.2b"})
    static final Parser<Selection.OfObjects> EXILED = Parser.<Selection.OfObjects>anyOf(
            opening("all").then(EXILED_WITH_THIS), opening("the").then(THE_EXILED));

    /** What "all" is said of: the cards that this object exiled, or every object of a kind. */
    static final Parser<Phrase<Selection.OfObjects>> ALL = anyOf(EXILED_WITH_THIS.map(Phrase::of), EVERY_ONE);

    static final Parser<Phrase<Selection.OfObjects>> ATTACHED_OBJECT = ATTACHED.map(attached -> scope -> {
        scope.mention(attached);
        return attached;
    });

    static final Parser<Phrase<Selection.OfObjects>> IT =
            opening("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it);

    /** Any object or group of objects that an effect can act on. */
    static final Parser<Phrase<Selection.OfObjects>> OBJECTS = anyOf(
            SEVERAL_TARGET_OBJECTS,
            opening("target").then(ONE_TARGET_OBJECT),
            THIS_OBJECT,
            ATTACHED_OBJECT,
            opening("that").then(THAT_ONE),
            IT,
            opening("all").then(ALL),
            opening("each").then(EVERY_ONE),
            opening("the").then(THE_EXILED).map(Phrase::of));

    /** Whose controller, after "that" or "the": "creature's controller". */
    static final Parser<Phrase<Selection.OfPlayers>> CONTROLLER_OF_THAT = phrase(
                    "artifact's", "creature's", "land's", "permanent's", "spell's")
            .then(phrase("controller"))
            .thenReturn(scope -> new Selection.ControllerOf(scope.that()));

    static final Parser<Phrase<Selection.OfPlayers>> THAT_PLAYER =
            phrase("player").thenReturn(Scope::thatPlayer);

    /** The controller of something that the words before mentioned, after "that". */
    static final Parser<Phrase<Selection.OfPlayers>> THAT_CONTROLLER = anyOf(
            phrase("spell or ability's controller")
                    .<Phrase<Selection.OfPlayers>>thenReturn(
                            scope -> new Selection.ControllerOf(scope.spellOrAbility())),
            CONTROLLER_OF_THAT);

    static final Parser<Phrase<Selection.OfPlayers>> ITS_CONTROLLER = opening("its controller")
            .<Phrase<Selection.OfPlayers>>thenReturn(scope -> new Selection.ControllerOf(scope.it()));

    static final Parser<Phrase<Selection.OfPlayers>> CONTROLLER = anyOf(
            opening("that").then(THAT_CONTROLLER),
            ITS_CONTROLLER,
            opening("the").then(CONTROLLER_OF_THAT));

    /**
     * The opponents who cast a spell earlier in the turn, which can have the name of a card that was found, after "each
     * opponent".
     */
    @Rule({"201.2", "608.2i"})
    static final Parser<Phrase<Selection.OfPlayers>> WHO_CAST = sequence(
            phrase("who cast a").then(Nouns.KIND_OF_SPELL).followedBy(Words.THIS_TURN),
            phrase("with the same name as that card")
                    .<Phrase<ObjectFilter>>thenReturn(
                            scope -> new ObjectFilter.SharesWith(Characteristic.NAME, scope.cards()))
                    .orElse(Phrase.of(new ObjectFilter.Any())),
            (spells, name) -> scope -> new Selection.Who(
                    new EventPattern.SpellCast(
                            Nouns.allOf(List.of(spells, name.in(scope))),
                            new Selection.EachPlayer(PlayerGroup.OPPONENTS)),
                    Period.THIS_TURN));

    /** Which players, after "each". */
    static final Parser<Phrase<Selection.OfPlayers>> EACH_OF = anyOf(
            phrase("opponent").then(WHO_CAST.orElse(Phrase.of(new Selection.EachPlayer(PlayerGroup.OPPONENTS)))),
            phrase("player").thenReturn(Phrase.of(new Selection.EachPlayer(PlayerGroup.ALL))),
            phrase("other player").thenReturn(Phrase.of(new Selection.Except(new Selection.You()))));

    static final Parser<Phrase<Selection.OfPlayers>> THAT_PLAYERS = anyOf(THAT_PLAYER, THAT_CONTROLLER);

    static final Parser<Phrase<Selection.OfPlayers>> THE_PLAYERS = anyOf(THAT_PLAYER, CONTROLLER_OF_THAT);

    /** Players in the third person. */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS = anyOf(
            opening("target").then(ONE_TARGET_PLAYER),
            opening("each").then(EACH_OF),
            opening("that").then(THAT_PLAYERS),
            opening("the").then(THE_PLAYERS),
            ITS_CONTROLLER);

    @Rule("109.5")
    static final Parser<Phrase<Selection.OfPlayers>> YOU = opening("you").thenReturn(Phrase.of(new Selection.You()));

    /**
     * What damage can be dealt to: players or objects. The words that both can begin with are read once, and what
     * follows them tells which it is.
     */
    @Rule("120.1")
    static final Parser<Phrase<Selection>> RECIPIENT = anyOf(
            ANY_TARGET,
            SEVERAL_TARGET_OBJECTS.map(References::widen),
            opening("target")
                    .then(anyOf(ONE_TARGET_PLAYER.map(References::widen), ONE_TARGET_OBJECT.map(References::widen))),
            opening("each").then(anyOf(EACH_OF.map(References::widen), EVERY_ONE.map(References::widen))),
            opening("that").then(anyOf(THAT_PLAYERS.map(References::widen), THAT_ONE.map(References::widen))),
            opening("the")
                    .then(anyOf(
                            THE_PLAYERS.map(References::widen), THE_EXILED.map(exiled -> widen(Phrase.of(exiled))))),
            ITS_CONTROLLER.map(References::widen),
            phrase("you").thenReturn(Phrase.of(new Selection.You())),
            THIS_OBJECT.map(References::widen),
            ATTACHED_OBJECT.map(References::widen),
            IT.map(References::widen),
            opening("all").then(ALL).map(References::widen));

    private References() {}

    private static Phrase<Selection> widen(Phrase<? extends Selection> phrase) {
        return phrase::in;
    }

    /** The words of a target: what, and whether the player that the words are about chooses it. */
    record Targeted(Phrase<Noun> noun, boolean isTheirChoice) {
        Targeted of(Phrase<ObjectFilter> whose) {
            return new Targeted(scope -> noun.in(scope).with(whose.in(scope)), isTheirChoice);
        }

        Targeted chosenByThem() {
            return new Targeted(noun, true);
        }

        TargetKind kind(Scope scope) {
            var kind = noun.in(scope).targets();
            return isTheirChoice ? new TargetKind.ChosenBy(scope.thatPlayer(), kind) : kind;
        }
    }
}
