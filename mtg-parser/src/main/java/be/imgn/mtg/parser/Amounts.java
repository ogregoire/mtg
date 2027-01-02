package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** Numbers in effects. */
@Rule("107.1")
final class Amounts {
    @Rule("107.3")
    static final Parser<Amount> NUMBER =
            Parser.<Amount>anyOf(phrase("X").thenReturn(new Amount.X()), number().map(Amount::of));

    /** The counters of a kind on the object that has the ability, as in "charge counters on this artifact". */
    @Rule({"122.1", "608.2h"})
    static final Parser<Amount> COUNTERS_ON_THIS = Counters.KIND
            .followedBy(Counters.WORD)
            .followedBy(phrase("on"))
            .followedBy(Nouns.THIS)
            .map(kind -> new Amount.CountersOn(new Selection.This(), kind));

    /** The counters of a kind on the object that the words before are about, as in "charge counters on it". */
    @Rule({"122.1", "608.2h"})
    static final Parser<Phrase<Amount>> COUNTERS_ON_IT = Counters.KIND
            .followedBy(Counters.WORD)
            .followedBy(phrase("on it"))
            .map(kind -> scope -> new Amount.CountersOn(scope.it(), kind));

    /** As many as something that is counted, as in "the number of Forests you control". */
    @Rule("608.2h")
    static final Parser<Amount> THE_NUMBER_OF =
            phrase("the number of").then(anyOf(COUNTERS_ON_THIS, Nouns.NOUN.map(Amounts::count)));

    /** What a player mentioned before has, as in "the number of Swamps they control". */
    static final Parser<Phrase<Amount>> NUMBER_OF_A_PLAYER = phrase("the number of")
            .then(anyOf(
                    phrase("cards in that player's hand")
                            .thenReturn(scope ->
                                    count(new Noun(new ObjectFilter.Any(), new PlayerZone.Hand(scope.thatPlayer())))),
                    Nouns.PERMANENT
                            .followedBy(phrase("they control"))
                            .map(filter -> scope -> count(new Noun(
                                    Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(scope.thatPlayer()))),
                                    Zone.BATTLEFIELD)))));

    @Rule("608.2h")
    static final Parser<Amount> FOR_EACH = phrase("for each")
            .then(anyOf(
                    phrase("of the exiled cards").thenReturn(new Amount.Count(new Selection.Exiled())),
                    COUNTERS_ON_THIS,
                    Nouns.NOUN.map(Amounts::count)));

    static final Parser<Stat> STAT = anyOf(
            phrase("power").thenReturn(Stat.POWER),
            phrase("toughness").thenReturn(Stat.TOUGHNESS),
            phrase("mana value").thenReturn(Stat.MANA_VALUE));

    /**
     * A numeric characteristic of the object that the sentence is about, as in "its power", or of what was sacrificed
     * to pay for the ability, as in "the sacrificed artifact's mana value".
     */
    @Rule({"608.2h", "608.2k"})
    static final Parser<Function<Selection.OfObjects, Amount>> STAT_OF = anyOf(
            phrase("its").then(STAT).map(stat -> its -> new Amount.StatOf(stat, its)),
            phrase("the sacrificed")
                    .then(phrase("artifact's", "creature's", "land's", "permanent's"))
                    .then(STAT)
                    .map(stat -> _ -> new Amount.StatOf(stat, new Selection.Sacrificed())));

    /** A numeric characteristic of the object that has the ability, as in "this creature's power". */
    @Rule("608.2h")
    static final Parser<Amount> STAT_OF_THIS =
            Nouns.THIS.then(string("'s")).then(STAT).map(stat -> new Amount.StatOf(stat, new Selection.This()));

    static final Parser<Stat> ITS_STAT = anyOf(
            phrase("its power").thenReturn(Stat.POWER),
            phrase("its toughness").thenReturn(Stat.TOUGHNESS),
            phrase("its mana value").thenReturn(Stat.MANA_VALUE));

    static final Parser<Phrase<Amount>> EQUAL_TO = phrase("equal to")
            .then(anyOf(
                    phrase("the number of").then(COUNTERS_ON_IT),
                    NUMBER_OF_A_PLAYER,
                    THE_NUMBER_OF.map(Phrase::of),
                    ITS_STAT.map(stat -> (Phrase<Amount>) scope -> new Amount.StatOf(stat, scope.it()))));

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

    static Amount times(Amount factor, Amount amount) {
        if (!(factor instanceof Amount.Fixed(var value))) {
            throw new UnclearTextException("X for each object");
        }
        return value == 1 ? amount : new Amount.Times(value, amount);
    }
}
