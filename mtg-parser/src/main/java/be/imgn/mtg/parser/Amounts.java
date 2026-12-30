package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;

/** Numbers in effects. */
@Rule("107.1")
final class Amounts {
    @Rule("107.3")
    static final Parser<Amount> NUMBER =
            Parser.<Amount>anyOf(phrase("X").thenReturn(new Amount.X()), number().map(Amount::of));

    /** As many as something that is counted, as in "the number of Forests you control". */
    @Rule("608.2h")
    static final Parser<Amount> THE_NUMBER_OF =
            phrase("the number of").then(Nouns.NOUN).map(Amounts::count);

    @Rule("608.2h")
    static final Parser<Amount> FOR_EACH = phrase("for each").then(Nouns.NOUN).map(Amounts::count);

    static final Parser<Stat> ITS_STAT = anyOf(
            phrase("its power").thenReturn(Stat.POWER),
            phrase("its toughness").thenReturn(Stat.TOUGHNESS),
            phrase("its mana value").thenReturn(Stat.MANA_VALUE));

    static final Parser<Phrase<Amount>> EQUAL_TO = phrase("equal to")
            .then(anyOf(THE_NUMBER_OF.map(Phrase::of), ITS_STAT.map(stat ->
                    (Phrase<Amount>) scope -> new Amount.StatOf(stat, scope.it()))));

    /** How many cards, as in "a card", "two cards" and "a card for each creature you control". */
    static final Parser<Amount> CARDS = anyOf(
                    phrase("a card").thenReturn(Amount.of(1)), NUMBER.followedBy(phrase("cards")))
            .optionallyFollowedBy(FOR_EACH, Amounts::times);

    /** How much life, as in "3 life", "that much life" and "life equal to its power". */
    static final Parser<Phrase<Amount>> LIFE = anyOf(
            NUMBER.followedBy(phrase("life"))
                    .optionallyFollowedBy(FOR_EACH, Amounts::times)
                    .map(Phrase::of),
            phrase("that much life").thenReturn(Phrase.of(new Amount.FromEvent())),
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
