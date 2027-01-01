package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Lists.andList;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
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

    private static final Parser<String> GET = phrase("gets", "get");

    private static final Parser<String> GAIN = phrase("gains", "gain", "has", "have");

    /** How changes begin, which is enough to recognise them without reading them. */
    static final Parser<String> VERB = anyOf(GET, GAIN);

    static final Parser<Modification> GETS = GET.then(sequence(
            SIZE,
            Amounts.FOR_EACH
                    .<Function<Modification.AddPowerAndToughness, Modification>>map(
                            count -> size -> forEach(size, count))
                    .orElse(size -> size),
            (size, change) -> change.apply(size)));

    /** A change for this turn that counts something: "gets -1/-1 until end of turn for each artifact you control". */
    @Rule("613.4c")
    static final Parser<Modification> GETS_THIS_TURN_FOR_EACH =
            GET.then(sequence(SIZE.followedBy(phrase("until end of turn")), Amounts.FOR_EACH, Changes::forEach));

    /** A change that counts what is attached to the object that it changes: "for each Equipment attached to it". */
    @Rule({"301.5a", "613.4c"})
    static final Parser<Function<Selection.OfObjects, Modification>> GETS_FOR_ITS_OWN = GET.then(sequence(
            SIZE,
            phrase("for each").then(Nouns.PERMANENT).followedBy(phrase("attached to it")),
            (size, filter) -> it -> forEach(
                    size,
                    new Amount.Count(new Objects(
                            Zone.BATTLEFIELD, Nouns.allOf(List.of(filter, new ObjectFilter.AttachedTo(it))))))));

    @Rule("613.1f")
    static final Parser<List<Modification>> GAINS = GAIN.then(andList(Keywords.KEYWORD))
            .map(keywords -> Keywords.flatten(keywords).stream()
                    .<Modification>map(Modification.GainAbility::new)
                    .toList());

    /** What makes something a creature besides its other types, as in "5/6 green Treefolk creature". */
    @Rule({"205.1b", "105.3"})
    static final Parser<List<Modification>> CREATURE = sequence(
            sequence(digits().map(Changes::fixed), string("/").then(digits()).map(Changes::fixed), Size::of)
                    .map(Modification.SetPowerAndToughness::new),
            Nouns.COLOR.zeroOrMore(),
            Types.SUBTYPE.zeroOrMore(),
            anyOf(
                    phrase("artifact creatures", "artifact creature")
                            .thenReturn(Set.of(CardType.ARTIFACT, CardType.CREATURE)),
                    phrase("creatures", "creature").thenReturn(Set.of(CardType.CREATURE))),
            (size, colors, subtypes, cardTypes) -> {
                var types = new TypeLine(Set.of(), cardTypes, Set.copyOf(subtypes));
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

    static Modification forEach(Modification.AddPowerAndToughness size, Amount count) {
        return new Modification.ForEach(count, size);
    }
}
