package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Numbers in effects. */
@Rule("107.1")
final class Amounts {
    /** A number that the text gives, in a word or in digits. */
    static final Parser<Amount> FIXED = number().map(Amount::of);

    @Rule("107.3")
    static final Parser<Amount> NUMBER = Parser.<Amount>anyOf(phrase("X").thenReturn(new Amount.X()), FIXED);

    /** How many, where one is said with an article: "a", "an", "two" and "X". */
    @Rule("107.1")
    static final Parser<Amount> COUNT = Parser.<Amount>anyOf(Words.ARTICLE.thenReturn(Amount.of(1)), NUMBER);

    /** The counters of a kind on the object that has the ability, as in "charge counters on this artifact". */
    @Rule({"122.1", "608.2h"})
    static final Parser<Amount> COUNTERS_ON_THIS = Counters.KIND
            .followedBy(Counters.WORD)
            .followedBy(phrase("on"))
            .followedBy(Nouns.THIS)
            .map(kind -> new Amount.CountersOn(new Selection.This(), kind));

    /** As many as something that is counted, as in "the number of Forests you control". */
    @Rule("608.2h")
    static final Parser<Amount> THE_NUMBER_OF =
            phrase("the number of").then(anyOf(COUNTERS_ON_THIS, Nouns.NOUN.map(Amounts::count)));

    /** What is counted after "for each". */
    @Rule("608.2h")
    static final Parser<Amount> COUNTED = anyOf(
            phrase("of the exiled cards").thenReturn(new Amount.Count(new Selection.Exiled())),
            COUNTERS_ON_THIS,
            Nouns.NOUN.map(Amounts::count));

    @Rule("608.2h")
    static final Parser<Amount> FOR_EACH = phrase("for each").then(COUNTED);

    /**
     * What is counted after "for each" for a player whom the words before named, as in "for each artifact they
     * control".
     */
    @Rule({"109.4", "608.2h"})
    static final Parser<Function<Selection.OfPlayers, Amount>> FOR_EACH_OF_THEIRS = phrase("for each")
            .then(Parser.<Function<Selection.OfPlayers, Amount>>anyOf(
                    phrase("of the exiled cards").thenReturn(_ -> new Amount.Count(new Selection.Exiled())),
                    COUNTERS_ON_THIS.map(counters -> _ -> counters),
                    sequence(
                            Nouns.NOUN,
                            phrase("they control").optional(),
                            (noun, theirs) -> theirs.isEmpty()
                                    ? _ -> count(noun)
                                    : player -> count(permanents(noun).with(new ObjectFilter.ControlledBy(player))))));

    /** How what is counted belongs to each object that a sentence is about, after a description that "other" begins. */
    @Rule({"205.3m", "301.5a", "608.2f"})
    static final Parser<Function<Function<UnaryOperator<Nouns.Description>, Noun>, Counted>> OF_EACH_ONE = anyOf(
            phrase("attached to it")
                    .thenReturn(noun -> attachedToIt(noun.apply(description -> description.after(Nouns.OTHER)))),
            phrase("that shares at least one creature type with it")
                    .thenReturn(noun -> sharingTypeWithIt(noun.apply(UnaryOperator.identity()))));

    /**
     * What is counted for the objects that a sentence is about, which "it" is in "for each Equipment attached to it".
     * In "for each other creature that shares at least one creature type with it", "other" is said of "it" as well: the
     * words after the description tell what "other" means, so it is read once before it.
     */
    @Rule({"301.5a", "608.2h"})
    static final Parser<Counted> FOR_EACH_OF_ITS = phrase("for each")
            .then(Parser.<Counted>anyOf(
                    COUNTERS_ON_THIS.map(counters -> new Counted(_ -> counters, Counting.ONCE)),
                    phrase("of the exiled cards")
                            .thenReturn(new Counted(_ -> new Amount.Count(new Selection.Exiled()), Counting.ONCE)),
                    opening("other")
                            .then(sequence(
                                    Nouns.NOUN_AFTER_ADJECTIVE,
                                    OF_EACH_ONE.optional(),
                                    (noun, ofEach) -> ofEach.map(counting -> counting.apply(noun))
                                            .orElseGet(() ->
                                                    once(noun.apply(description -> description.after(Nouns.OTHER)))))),
                    sequence(
                            Nouns.NOUN_BUT_OTHER,
                            phrase("attached to it").optional(),
                            (noun, attached) -> attached.isEmpty() ? once(noun) : attachedToIt(noun))));

    static final Parser<Stat> STAT = anyOf(
            phrase("power").thenReturn(Stat.POWER),
            phrase("toughness").thenReturn(Stat.TOUGHNESS),
            phrase("mana value").thenReturn(Stat.MANA_VALUE));

    /**
     * A numeric characteristic of the object that the sentence is about, as in "its power", or of what was sacrificed
     * to pay for the ability, as in "the sacrificed artifact's mana value".
     */
    @Rule({"608.2h", "608.2k"})
    static final Parser<Amount> OF_SACRIFICED = phrase("sacrificed")
            .then(phrase("artifact's", "creature's", "land's", "permanent's"))
            .then(STAT)
            .map(stat -> new Amount.StatOf(stat, new Selection.Sacrificed()));

    /** A numeric characteristic of the object that a sentence is about, or of what was sacrificed. */
    @Rule({"608.2h", "608.2k"})
    static final Parser<Function<Selection.OfObjects, Amount>> STAT_OF = anyOf(
            phrase("its").then(STAT).map(stat -> its -> new Amount.StatOf(stat, its)),
            phrase("the").then(OF_SACRIFICED).map(amount -> _ -> amount));

    /** A numeric characteristic of the object that has the ability, as in "this creature's power". */
    @Rule("608.2h")
    static final Parser<Amount> STAT_OF_THIS =
            Nouns.THIS.then(string("'s")).then(STAT).map(stat -> new Amount.StatOf(stat, new Selection.This()));

    static final Parser<Stat> ITS_STAT = phrase("its").then(STAT);

    /**
     * What is counted after "the number of", where the words before can have named the object or the player that it
     * belongs to: "charge counters on it", "cards in that player's hand" and "Swamps they control".
     */
    @Rule({"109.4", "122.1", "608.2h"})
    static final Parser<Phrase<Amount>> NUMBER_OF_THEIRS = Parser.<Phrase<Amount>>anyOf(
            sequence(
                    Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on")),
                    Parser.<Phrase<Selection.OfObjects>>anyOf(
                            phrase("it").thenReturn(Scope::it), Nouns.THIS.thenReturn(Phrase.of(new Selection.This()))),
                    (kind, objects) -> scope -> new Amount.CountersOn(objects.in(scope), kind)),
            phrase("cards in that player's hand")
                    .thenReturn(
                            scope -> count(new Noun(new ObjectFilter.Any(), new PlayerZone.Hand(scope.thatPlayer())))),
            sequence(
                    Nouns.NOUN,
                    phrase("they control").optional(),
                    (noun, theirs) -> theirs.isEmpty()
                            ? Phrase.of(count(noun))
                            : scope ->
                                    count(permanents(noun).with(new ObjectFilter.ControlledBy(scope.thatPlayer())))));

    static final Parser<Phrase<Amount>> EQUAL_TO = phrase("equal to")
            .then(anyOf(phrase("the number of").then(NUMBER_OF_THEIRS), ITS_STAT.map(stat ->
                    (Phrase<Amount>) scope -> new Amount.StatOf(stat, scope.it()))));

    /** How many cards, as in "a card", "two cards" and "a card for each creature you control". */
    static final Parser<Amount> CARDS = anyOf(
                    phrase("a card", "an additional card").thenReturn(Amount.of(1)), NUMBER.followedBy(phrase("cards")))
            .optionallyFollowedBy(FOR_EACH, Amounts::times);

    /** How much life, as in "3 life", "that much life" and "life equal to its power". */
    static final Parser<Phrase<Amount>> LIFE = anyOf(
            NUMBER.followedBy(phrase("life"))
                    .optionallyFollowedBy(FOR_EACH, Amounts::times)
                    .map(Phrase::of),
            phrase("that much life").thenReturn(Phrase.of(new Amount.EventAmount())),
            phrase("life").then(EQUAL_TO));

    private Amounts() {}

    private static Amount count(Noun noun) {
        return new Amount.Count(noun.objects());
    }

    /** Returns the noun if it describes permanents, which alone can be controlled or attached. */
    @Rule({"109.4", "301.5a"})
    private static Noun permanents(Noun noun) {
        if (!noun.zone().equals(Zone.BATTLEFIELD)) {
            throw new UnclearTextException("Only permanents are controlled or attached");
        }
        return noun;
    }

    private static Counted once(Noun noun) {
        return new Counted(_ -> count(noun), Counting.ONCE);
    }

    private static Counted attachedToIt(Noun noun) {
        return new Counted(it -> count(permanents(noun).with(new ObjectFilter.AttachedTo(it))), Counting.FOR_ITS_OWN);
    }

    /** The other permanents that have a creature type of the object that they are counted for. */
    @Rule({"205.3m", "608.2f"})
    private static Counted sharingTypeWithIt(Noun others) {
        var it = new Selection.Each.It();
        var sharing = permanents(others)
                .with(new ObjectFilter.Other(it))
                .with(new ObjectFilter.SharesWith(Characteristic.CREATURE_TYPE, it));
        return new Counted(_ -> count(sharing), Counting.FOR_EACH_ALIKE);
    }

    static Amount times(Amount factor, Amount amount) {
        if (!(factor instanceof Amount.Fixed(var value))) {
            throw new UnclearTextException("X for each object");
        }
        return value == 1 ? amount : new Amount.Times(value, amount);
    }

    /**
     * How what a sentence counts depends on the objects that the sentence is about: not at all, by what belongs to each
     * of them, as what is attached to it does, or by what each of them is like, as what shares a type with it.
     */
    enum Counting {
        ONCE,
        FOR_ITS_OWN,
        FOR_EACH_ALIKE
    }

    /**
     * What a sentence counts.
     *
     * @param amount the amount, for the objects that the sentence is about
     * @param counting how the amount depends on those objects
     */
    record Counted(Function<Selection.OfObjects, Amount> amount, Counting counting) {}
}
