package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.ActivationLimit;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** What must be true for an ability to work. */
final class Conditions {
    /** A land with two land types, such as "Urza's Mine". */
    @Rule("205.3i")
    static final Parser<ObjectFilter> URZAS = string("Urza's")
            .then(Types.SUBTYPE)
            .map(type ->
                    Nouns.allOf(List.of(new ObjectFilter.OfSubtype(LandType.URZAS), new ObjectFilter.OfSubtype(type))));

    /**
     * The spell of the event has the name of a card that this object exiled. The words after it can call the cards that
     * this object exiled and that are not that card "the other".
     */
    @Rule({"201.2a", "607.2a", "607.3"})
    static final Condition NAMED_AS_EXILED = new Condition.Matches(
            new Selection.FromEvent(EventRole.OBJECT),
            new ObjectFilter.SharesWith(Characteristic.NAME, new Selection.ExiledWith(new Selection.This())));

    /** The object with the ability is tapped. */
    @Rule("701.26a")
    static final Condition IS_TAPPED = new Condition.Matches(new Selection.This(), ObjectFilter.State.TAPPED);

    /**
     * What the object with the ability is, after "is", when the word is not "tapped", which an event can begin with.
     */
    @Rule({"301.5a", "701.26a"})
    static final Parser<Condition> IS_BUT_TAPPED = Parser.<Condition>anyOf(
            phrase("untapped").thenReturn(new Condition.Matches(new Selection.This(), ObjectFilter.State.UNTAPPED)),
            phrase("equipped").thenReturn(new Condition.IsEquipped(new Selection.This())));

    /**
     * The counters that the object with the ability has at least a number of: "has five or more charge counters on it".
     */
    @Rule("122.1")
    static final Parser<Condition> HAS_COUNTERS = sequence(
            phrase("has").then(Amounts.NUMBER).followedBy(phrase("or more")),
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on it")),
            (amount, kind) -> new Condition.Compare(
                    new Amount.CountersOn(new Selection.This(), kind), Comparison.AT_LEAST, amount));

    /** What is true of the object with the ability, after the words that name it. */
    @Rule({"122.1", "301.5a", "701.26a"})
    static final Parser<Condition> OF_THIS = Parser.<Condition>anyOf(
            phrase("is")
                    .then(Parser.<Condition>anyOf(
                            IS_BUT_TAPPED, phrase("tapped").thenReturn(IS_TAPPED))),
            HAS_COUNTERS);

    /** The permanents that "you" control, after "you control": none of a kind, or one of each of one or two kinds. */
    @Rule("109.4")
    static final Parser<Condition> CONTROLLED = Parser.<Condition>anyOf(
            phrase("no").then(Nouns.PERMANENT).map(filter -> new Condition.Unless(new Condition.Exists(yours(filter)))),
            Words.ARTICLE
                    .then(Nouns.PERMANENT)
                    .map(Conditions::controlled)
                    .optionallyFollowedBy(
                            phrase("and").then(Words.ARTICLE).then(URZAS).map(Conditions::controlled),
                            (first, second) -> new Condition.AllOf(List.of(first, second))));

    /** Where "you" cast the object with the ability from, after "you cast". */
    @Rule("601.2a")
    static final Parser<Condition> CAST_IT = phrase("it from your hand")
            .thenReturn(new Condition.Cast(
                    new Selection.You(), new Selection.This(), new PlayerZone.Hand(new Selection.You())));

    /** What is true of "you", after that word, when the verb is not "cast", which an event can begin with. */
    static final Parser<Condition> OF_YOU_BUT_CAST = Parser.<Condition>anyOf(
            phrase("control").then(CONTROLLED),
            phrase("have")
                    .then(Amounts.NUMBER)
                    .followedBy(phrase("or less life"))
                    .map(amount -> new Condition.Compare(
                            new Amount.LifeTotal(new Selection.You()), Comparison.AT_MOST, amount)));

    /** What is true of "you", after that word. */
    static final Parser<Condition> OF_YOU =
            Parser.<Condition>anyOf(OF_YOU_BUT_CAST, phrase("cast").then(CAST_IT));

    /** A permanent of a kind that the defending player controls. */
    @Rule({"506.2", "508.1c"})
    static final Parser<Condition> DEFENDER_CONTROLS = phrase("defending player controls")
            .then(Words.ARTICLE)
            .then(Nouns.PERMANENT)
            .map(filter -> new Condition.Exists(new Objects(
                    Zone.BATTLEFIELD,
                    Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(new Selection.DefendingPlayer()))))));

    /**
     * Another creature that does the same in combat, and whose power is greater than that of the object with the
     * ability: "a creature with greater power also attacks".
     */
    @Rule({"508.1c", "509.1b"})
    static final Parser<Condition> GREATER_POWER_ALSO = phrase("a creature with greater power also")
            .then(Parser.anyOf(
                    phrase("attacks").thenReturn(ObjectFilter.State.ATTACKING),
                    phrase("blocks").thenReturn(ObjectFilter.State.BLOCKING)))
            .map(Conditions::withGreaterPower);

    /** A card of a kind among those that the abilities of this object exiled, after "a". */
    @Rule("607.2a")
    static final Parser<Condition> CARD_EXILED_IS = sequence(
            phrase("card exiled with").then(References.THIS),
            phrase("is").then(Words.ARTICLE).then(Nouns.CARD),
            (_, cards) -> new Condition.Exists(new Objects(
                    Zone.EXILE, Nouns.allOf(List.of(new Selection.ExiledWith(new Selection.This()), cards)))));

    /** Damage that was dealt to an opponent earlier in the turn, after "an opponent". */
    @Rule({"120.1", "608.2i"})
    static final Parser<Condition> WAS_DEALT_DAMAGE = phrase("was dealt damage")
            .followedBy(Words.THIS_TURN)
            .thenReturn(new Condition.Happened(
                    new EventPattern.IsDealtDamage(
                            new DamageRecipients.Players(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
                    Period.THIS_TURN));

    /**
     * What can be true, in words that begin neither with "you", with the object with the ability, with "a" or "an",
     * which events can also begin with, nor with "it's".
     */
    static final Parser<Condition> OF_NEITHER = Parser.<Condition>anyOf(
            phrase("it has the same name as one of the")
                    .then(References.EXILED_WITH_THIS)
                    .map(Conditions::namedAs),
            DEFENDER_CONTROLS,
            sequence(
                    Words.ALL_WITHIN.then(Nouns.PERMANENT),
                    phrase("are").then(Types.SUBTYPE_NOUN),
                    (permanents, type) -> new Condition.AllMatch(
                            new Objects(Zone.BATTLEFIELD, permanents), new ObjectFilter.OfSubtype(type))));

    /** Whose turn it is, after "it's". */
    @Rule("102.1")
    static final Parser<Condition> YOUR_TURN =
            phrase("your turn").thenReturn(new Condition.DuringTurnOf(new Selection.You()));

    /**
     * What can be true of anything but "you", in words that do not begin with "it's", which a kind of object can also
     * follow. Each alternative begins with a word of its own.
     */
    static final Parser<Condition> OF_OTHERS_BUT_ITS = Parser.<Condition>anyOf(
            OF_NEITHER,
            phrase("a").then(CARD_EXILED_IS),
            References.THIS.then(OF_THIS),
            phrase("an opponent").then(WAS_DEALT_DAMAGE));

    /** What can be true of anything but "you". */
    static final Parser<Condition> OF_OTHERS =
            Parser.<Condition>anyOf(OF_OTHERS_BUT_ITS, phrase("it's").then(YOUR_TURN));

    /** Something that is true or not. What is said of "you" is read after that word. */
    static final Parser<Condition> CONDITION = Parser.anyOf(phrase("you").then(OF_YOU), OF_OTHERS);

    /** A card in the hand of "you". */
    @Rule("402.1")
    static final Condition A_CARD_IN_HAND =
            new Condition.Exists(new Objects(new PlayerZone.Hand(new Selection.You()), new ObjectFilter.Any()));

    /** What a player had as the turn began: no cards in hand. */
    @Rule({"500.1", "608.2i"})
    static final Condition HAD_NO_CARDS = new Condition.AtBeginningOfTurn(new Condition.Unless(A_CARD_IN_HAND));

    /** What a player had as the turn began: a card in hand. */
    @Rule({"500.1", "608.2i"})
    static final Condition HAD_A_CARD = new Condition.AtBeginningOfTurn(A_CARD_IN_HAND);

    /** How much mana a player has that was not spent. */
    @Rule("106.4")
    static final Parser<Amount> UNSPENT_MANA =
            phrase("the amount of unspent mana you have").thenReturn(new Amount.UnspentMana(new Selection.You()));

    /** A condition at the end of a sentence, which can be about what the sentence mentions: "if its mana value is". */
    @Rule("608.2c")
    static final Parser<Phrase<Condition>> AFTER = Parser.<Phrase<Condition>>anyOf(
            sequence(
                    Amounts.ITS_STAT.followedBy(phrase("is equal to")),
                    UNSPENT_MANA,
                    (stat, amount) -> scope ->
                            new Condition.Compare(new Amount.StatOf(stat, scope.it()), Comparison.EQUAL, amount)),
            phrase("you had no cards in hand at the beginning of this turn").thenReturn(Phrase.of(HAD_NO_CARDS)));

    @Rule("602.1b")
    static final Parser<ActivationLimit> LIMIT = phrase("Activate only")
            .then(Parser.<ActivationLimit>anyOf(
                    phrase("as a sorcery").thenReturn(new ActivationLimit.AsSorcery()),
                    phrase("once each turn").thenReturn(new ActivationLimit.TimesEachTurn(1)),
                    phrase("during your")
                            .then(Parser.<Condition>anyOf(
                                    phrase("turn").thenReturn(new Condition.DuringTurnOf(new Selection.You())),
                                    phrase("upkeep")
                                            .thenReturn(new Condition.During(
                                                    new TurnPeriod.Step(TurnPart.UPKEEP), new Selection.You()))))
                            .map(ActivationLimit.OnlyIf::new),
                    phrase("if").then(CONDITION).map(ActivationLimit.OnlyIf::new)))
            .followedBy(".");

    private Conditions() {}

    /** The spell of the event has the name of one of the cards that the words name. */
    @Rule({"201.2a", "607.2a"})
    private static Condition namedAs(Selection.OfObjects cards) {
        return new Condition.Matches(
                new Selection.FromEvent(EventRole.OBJECT), new ObjectFilter.SharesWith(Characteristic.NAME, cards));
    }

    /** A creature in a role in combat whose power is greater than that of the object with the ability. */
    private static Condition withGreaterPower(ObjectFilter role) {
        var greater = new ObjectFilter.WithStat(
                Stat.POWER, Comparison.GREATER, new Amount.StatOf(Stat.POWER, new Selection.This()));
        return new Condition.Exists(new Objects(
                Zone.BATTLEFIELD, Nouns.allOf(List.of(new ObjectFilter.OfType(CardType.CREATURE), role, greater))));
    }

    private static Condition controlled(ObjectFilter filter) {
        return new Condition.Exists(yours(filter));
    }

    private static Objects yours(ObjectFilter filter) {
        return new Objects(
                Zone.BATTLEFIELD, Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(new Selection.You()))));
    }
}
