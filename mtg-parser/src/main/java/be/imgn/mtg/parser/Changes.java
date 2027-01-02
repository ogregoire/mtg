package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Lists.andList;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Size;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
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
    static final Parser<Modification.AddPowerAndToughness> SIZE =
            sequence(SIGNED, string("/").then(SIGNED), Size::of).map(Modification.AddPowerAndToughness::new);

    static final Parser<String> GET = phrase("gets", "get");

    /** The verb of what objects have of their own in a static ability: "has" and "have". */
    static final Parser<String> HAVE = phrase("has", "have");

    /** The verb of what objects get from an effect: "gains" and "gain". */
    static final Parser<String> GAIN_ONLY = phrase("gains", "gain");

    static final Parser<String> GAIN = anyOf(GAIN_ONLY, HAVE);

    /** How changes begin, which is enough to recognise them without reading them. */
    static final Parser<String> VERB = anyOf(GET, GAIN);

    static final Parser<Modification> GETS = GET.then(sequence(
            SIZE,
            Amounts.FOR_EACH
                    .<Function<Modification.AddPowerAndToughness, Modification>>map(
                            count -> size -> forEach(size, count))
                    .orElse(size -> size),
            (size, change) -> change.apply(size)));

    /** The abilities that objects gain or have, after the verb: "flying and first strike". */
    @Rule("613.1f")
    static final Parser<List<Modification>> ABILITIES = andList(Keywords.KEYWORD)
            .map(keywords -> Keywords.flatten(keywords).stream()
                    .<Modification>map(Modification.GainAbility::new)
                    .toList());

    @Rule("613.1f")
    static final Parser<List<Modification>> GAINS = GAIN.then(ABILITIES);

    private static final Parser<String> CREATURE_WORD = phrase("creatures", "creature");

    /** What makes something a creature besides its other types, as in "5/6 green Treefolk creature". */
    @Rule({"205.1b", "105.3"})
    static final Parser<List<Modification>> CREATURE = sequence(
            sequence(digits().map(Changes::fixed), string("/").then(digits()).map(Changes::fixed), Size::of)
                    .map(Modification.SetPowerAndToughness::new),
            Nouns.COLOR.zeroOrMore(),
            Types.SUBTYPE.zeroOrMore(),
            anyOf(
                    phrase("artifact").then(CREATURE_WORD).thenReturn(Sets.set(CardType.ARTIFACT, CardType.CREATURE)),
                    CREATURE_WORD.thenReturn(Set.of(CardType.CREATURE))),
            (size, colors, subtypes, cardTypes) -> {
                var types = new TypeLine(Set.of(), cardTypes, Sets.setCopy(subtypes));
                return colors.isEmpty()
                        ? List.of(new Modification.AddTypes(types), size)
                        : List.of(
                                new Modification.AddTypes(types),
                                new Modification.SetColors(Sets.setCopy(colors)),
                                size);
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

    static Modification forEach(Modification.AddPowerAndToughness size, Amount count) {
        return new Modification.ForEach(count, size);
    }
}
