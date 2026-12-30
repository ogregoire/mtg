package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Lists.andList;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Changes to power, toughness and abilities. */
@Rule("613.1")
final class Changes {
    static final Parser<Amount> SIGNED =
            anyOf(string("+").then(unsigned()), string("-").then(unsigned()).map(amount -> switch (amount) {
                case Amount.Fixed(var value) -> Amount.of(-value);
                default -> new Amount.Times(-1, amount);
            }));

    @Rule("613.4c")
    static final Parser<Modification.AddPowerToughness> SIZE =
            sequence(SIGNED, string("/").then(SIGNED), Modification.AddPowerToughness::new);

    private static final Parser<String> GET = phrase("gets", "get");

    private static final Parser<String> GAIN = phrase("gains", "gain", "has", "have");

    /** How changes begin, which is enough to recognise them without reading them. */
    static final Parser<String> VERB = anyOf(GET, GAIN);

    static final Parser<Modification> GETS = GET.then(SIZE.optionallyFollowedBy(Amounts.FOR_EACH, Changes::forEach))
            .map(change -> change);

    @Rule("613.1f")
    static final Parser<List<Modification>> GAINS = GAIN.then(andList(Keywords.KEYWORD))
            .map(keywords -> Keywords.flatten(keywords).stream()
                    .<Modification>map(Modification.GainAbility::new)
                    .toList());

    /** What makes something a creature besides its other types, as in "5/6 green Treefolk creature". */
    @Rule({"205.1b", "105.3"})
    static final Parser<List<Modification>> CREATURE = sequence(
            sequence(
                    digits().map(Changes::fixed),
                    string("/").then(digits()).map(Changes::fixed),
                    Modification.SetPowerToughness::new),
            Nouns.COLOR.zeroOrMore(),
            Types.SUBTYPE.zeroOrMore().followedBy(phrase("creatures", "creature")),
            (size, colors, subtypes) -> {
                var types = new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.copyOf(subtypes));
                return colors.isEmpty()
                        ? List.of(new Modification.AddTypes(types), size)
                        : List.of(
                                new Modification.AddTypes(types), new Modification.SetColors(Set.copyOf(colors)), size);
            });

    static final Parser<List<Modification>> CHANGES = anyOf(
            GETS.map(List::of)
                    .optionallyFollowedBy(
                            phrase("and").then(GAINS),
                            (size, abilities) -> Stream.concat(size.stream(), abilities.stream())
                                    .toList()),
            GAINS);

    private Changes() {}

    private static Amount fixed(String digits) {
        return Amount.of(Integer.parseInt(digits));
    }

    private static Parser<Amount> unsigned() {
        return Parser.<Amount>anyOf(
                string("X").thenReturn(new Amount.X()),
                digits().map(Integer::parseInt).map(Amount::of));
    }

    static Modification.AddPowerToughness forEach(Modification.AddPowerToughness size, Amount count) {
        return new Modification.AddPowerToughness(multiple(size.power(), count), multiple(size.toughness(), count));
    }

    private static Amount multiple(Amount factor, Amount count) {
        return factor.equals(Amount.of(0)) ? factor : Amounts.times(factor, count);
    }
}
