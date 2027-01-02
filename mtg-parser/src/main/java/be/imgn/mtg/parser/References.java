package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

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
import java.util.stream.Stream;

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
    static final Parser<Quantity> NUMBER_OF_TARGETS = Lists.orList(Amounts.NUMBER)
            .followedBy(Words.TARGET_WITHIN)
            .map(numbers -> numbers.size() == 1 ? numbers.getFirst() : new Quantity.OneOf(numbers));

    /** A number that can be lower, as in "up to two". */
    static final Parser<Quantity> UP_TO = opening("up to").then(Amounts.NUMBER).map(Quantity.UpTo::new);

    static final Parser<Quantity> SEVERAL_TARGETS = anyOf(NUMBER_OF_TARGETS, UP_TO.followedBy(Words.TARGET_WITHIN));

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
            anyOf(SEVERAL_TARGET_OBJECTS, Words.TARGET.then(ONE_TARGET_OBJECT));

    /** A target that is not the object with the ability: "another target artifact card from your graveyard". */
    @Rule({"109.2", "115.1"})
    static final Parser<Phrase<Selection.OfObjects>> OTHER_TARGET = opening("another")
            .then(Words.TARGET_WITHIN)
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

    static final Parser<Phrase<Selection.OfPlayers>> TARGET_PLAYERS = Words.TARGET.then(ONE_TARGET_PLAYER);

    @Rule("115.4")
    static final Parser<Phrase<Selection>> ANY_TARGET = phrase("any target")
            .thenReturn(scope -> scope.target(new Target(Amount.of(1), new TargetKind.AnyTarget())));

    static final Parser<Phrase<Selection.OfObjects>> THIS_OBJECT = THIS.thenReturn(References::thisObject);

    /** The object with the ability, when the text has its name. */
    static final Parser<Phrase<Selection.OfObjects>> NAMED = string("~").thenReturn(References::thisObject);

    /** The object with the ability, after "this": "this creature". */
    static final Parser<Phrase<Selection.OfObjects>> THIS_ONE = Nouns.THIS_KIND.thenReturn(References::thisObject);

    /** Every object of a kind, after "all" or "each". */
    static final Parser<Phrase<Selection.OfObjects>> EVERY_ONE =
            SUBJECTS.map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    static final Parser<Phrase<Selection.OfObjects>> EVERY =
            Words.ALL.or(opening("each")).then(EVERY_ONE);

    /**
     * Objects that the player chooses only as the effect is applied, because nothing calls them targets, after the
     * words that say how many.
     */
    @Rule({"115.10a", "608.2d"})
    static final Parser<Function<Quantity, Phrase<Selection.OfObjects>>> CHOSEN_ONES = Nouns.NOUN.map(
            noun -> quantity -> Phrase.of(new Selection.Chosen(new Selection.You(), quantity, noun.objects())));

    /** One object that the player chooses as the effect is applied: "a creature you control". */
    static final Parser<Phrase<Selection.OfObjects>> ONE_CHOSEN =
            Words.ARTICLE.then(CHOSEN_ONES).map(chosen -> chosen.apply(Amount.of(1)));

    /** Up to a number of objects: targets, or objects that the player chooses as the effect is applied. */
    @Rule({"115.1", "115.10a"})
    static final Parser<Phrase<Selection.OfObjects>> UP_TO_OBJECTS = sequence(
            UP_TO,
            anyOf(Words.TARGET_WITHIN.then(TARGETED), CHOSEN_ONES),
            (quantity, objects) -> objects.apply(quantity));

    /**
     * The targets that a number is the number of, after that number: "target creatures", and "or two target creatures"
     * when the player chooses how many.
     */
    static final Parser<Function<Amount, Phrase<Selection.OfObjects>>> TARGETS_AFTER_NUMBER = sequence(
            Lists.orListTail(Amounts.NUMBER).orElse(List.of()),
            Words.TARGET_WITHIN.then(TARGETED),
            (more, targeted) -> first -> targeted.apply(
                    more.isEmpty()
                            ? first
                            : new Quantity.OneOf(Stream.concat(Stream.of(first), more.stream())
                                    .toList())));

    /** A fixed number of targets: "two target creatures", "one or two target creatures". */
    static final Parser<Phrase<Selection.OfObjects>> NUMBERED_TARGETS =
            sequence(NUMBER_OF_TARGETS, TARGETED, (quantity, targeted) -> targeted.apply(quantity));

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
            Words.ALL.then(EXILED_WITH_THIS), opening("the").then(THE_EXILED));

    /** What "all" is said of: the cards that this object exiled, or every object of a kind. */
    static final Parser<Phrase<Selection.OfObjects>> ALL = anyOf(EXILED_WITH_THIS.map(Phrase::of), EVERY_ONE);

    static final Parser<Phrase<Selection.OfObjects>> ATTACHED_OBJECT = ATTACHED.map(attached -> scope -> {
        scope.mention(attached);
        return attached;
    });

    static final Parser<Phrase<Selection.OfObjects>> IT =
            opening("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it);

    /** The object with the ability, when the text says "this" and what it is. */
    static final Parser<Phrase<Selection.OfObjects>> THIS_WORD = opening("this").then(THIS_ONE);

    /** Objects whose description begins with "target", "that" or "each", and what this object is attached to. */
    static final Parser<Phrase<Selection.OfObjects>> POINTED = anyOf(
            Words.TARGET.then(ONE_TARGET_OBJECT),
            ATTACHED_OBJECT,
            opening("that").then(THAT_ONE),
            opening("each").then(EVERY_ONE));

    /**
     * An object or a group of objects whose description begins with a determiner of its own, or which is named. Not
     * among them: the descriptions that begin with a number, with "this", with "it" or with "all", which other words
     * can follow in some sentences.
     */
    static final Parser<Phrase<Selection.OfObjects>> REFERRED_BUT_ALL =
            anyOf(POINTED, NAMED, opening("the").then(THE_EXILED).map(Phrase::of));

    /** An object or a group of objects whose description begins with a determiner of its own, or which is named. */
    static final Parser<Phrase<Selection.OfObjects>> REFERRED = anyOf(REFERRED_BUT_ALL, Words.ALL.then(ALL));

    /** Any object or group of objects that an effect can act on. */
    static final Parser<Phrase<Selection.OfObjects>> OBJECTS = anyOf(SEVERAL_TARGET_OBJECTS, REFERRED, THIS_WORD, IT);

    /** One or more targets, or objects that the player chooses as the effect is applied. */
    @Rule({"115.1", "115.10a"})
    static final Parser<Phrase<Selection.OfObjects>> TARGETS_OR_CHOSEN =
            anyOf(ONE_CHOSEN, UP_TO_OBJECTS, NUMBERED_TARGETS, Words.TARGET.then(ONE_TARGET_OBJECT));

    /**
     * Any object or group of objects that an effect can act on, or objects that the player chooses as the effect is
     * applied, except "it".
     */
    static final Parser<Phrase<Selection.OfObjects>> OBJECTS_OR_CHOSEN =
            anyOf(UP_TO_OBJECTS, NUMBERED_TARGETS, ONE_CHOSEN, REFERRED, THIS_WORD);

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

    /** Which players, after "each", when the text does not say "each other". */
    static final Parser<Phrase<Selection.OfPlayers>> EACH_BUT_OTHER = anyOf(
            phrase("opponent").then(WHO_CAST.orElse(Phrase.of(new Selection.EachPlayer(PlayerGroup.OPPONENTS)))),
            phrase("player").thenReturn(Phrase.of(new Selection.EachPlayer(PlayerGroup.ALL))));

    /** Every player except "you", after "each other". */
    @Rule("102.1")
    static final Parser<Phrase<Selection.OfPlayers>> OTHER_PLAYER =
            phrase("player").thenReturn(Phrase.of(new Selection.Except(new Selection.You())));

    /** Which players, after "each". */
    static final Parser<Phrase<Selection.OfPlayers>> EACH_OF =
            anyOf(EACH_BUT_OTHER, phrase("other").then(OTHER_PLAYER));

    /** Every object of a kind whose description does not begin with "other", after "each". */
    static final Parser<Phrase<Selection.OfObjects>> EVERY_ONE_BUT_OTHER =
            Nouns.NOUN_BUT_OTHER.map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    /** Every other object of a kind, after "all other", when the word "cards" does not follow at once. */
    static final Parser<Phrase<Selection.OfObjects>> EVERY_OTHER_BUT_CARDS =
            Nouns.NOUN_AFTER_OTHER_BUT_CARDS.map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    /** Every other object of a kind, after "each other". */
    static final Parser<Phrase<Selection.OfObjects>> EVERY_OTHER_ONE =
            Nouns.NOUN_AFTER_OTHER.map(noun -> Phrase.of(new Selection.Every(noun.objects())));

    /** The noun of an object that the words before mentioned, after "that", when it is not a spell. */
    static final Parser<Phrase<Selection.OfObjects>> THAT_ONE_BUT_SPELL = phrase(
                    "artifact", "card", "creature", "enchantment", "land", "permanent")
            .thenReturn(Scope::that);

    /** What "that spell" begins: the spell that the words before mentioned, or the controller of a spell or ability. */
    static final Parser<Phrase<Selection>> THAT_SPELL = phrase("spell")
            .then(phrase("or ability's controller")
                    .<Phrase<Selection>>thenReturn(scope -> new Selection.ControllerOf(scope.spellOrAbility()))
                    .orElse(Scope::that));

    static final Parser<Phrase<Selection.OfPlayers>> THAT_PLAYERS = anyOf(THAT_PLAYER, THAT_CONTROLLER);

    static final Parser<Phrase<Selection.OfPlayers>> THE_PLAYERS = anyOf(THAT_PLAYER, CONTROLLER_OF_THAT);

    /** Players in the third person whose description begins neither with "that" nor with "target". */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS_BUT_THAT_OR_TARGET =
            anyOf(opening("each").then(EACH_OF), opening("the").then(THE_PLAYERS), ITS_CONTROLLER);

    /** Players in the third person whose description does not begin with "that". */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS_BUT_THAT =
            anyOf(Words.TARGET.then(ONE_TARGET_PLAYER), PLAYERS_BUT_THAT_OR_TARGET);

    /** Players in the third person. */
    static final Parser<Phrase<Selection.OfPlayers>> PLAYERS =
            anyOf(PLAYERS_BUT_THAT, opening("that").then(THAT_PLAYERS));

    /** Players or objects, after "each". "Other" can be said of both, and is read once. */
    static final Parser<Phrase<Selection>> EACH_ONE = anyOf(
            phrase("other").then(anyOf(OTHER_PLAYER.map(References::widen), EVERY_OTHER_ONE.map(References::widen))),
            EACH_BUT_OTHER.map(References::widen),
            EVERY_ONE_BUT_OTHER.map(References::widen));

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
            Words.TARGET.then(
                    anyOf(ONE_TARGET_PLAYER.map(References::widen), ONE_TARGET_OBJECT.map(References::widen))),
            opening("each").then(EACH_ONE),
            opening("that")
                    .then(anyOf(
                            THAT_PLAYER.map(References::widen),
                            CONTROLLER_OF_THAT.map(References::widen),
                            THAT_SPELL,
                            THAT_ONE_BUT_SPELL.map(References::widen))),
            opening("the")
                    .then(anyOf(
                            THE_PLAYERS.map(References::widen), THE_EXILED.map(exiled -> widen(Phrase.of(exiled))))),
            ITS_CONTROLLER.map(References::widen),
            phrase("you").thenReturn(Phrase.of(new Selection.You())),
            THIS_OBJECT.map(References::widen),
            ATTACHED_OBJECT.map(References::widen),
            IT.map(References::widen),
            Words.ALL.then(ALL).map(References::widen));

    private References() {}

    private static Selection.OfObjects thisObject(Scope scope) {
        scope.mention(new Selection.This());
        return new Selection.This();
    }

    static Phrase<Selection> widen(Phrase<? extends Selection> phrase) {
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
