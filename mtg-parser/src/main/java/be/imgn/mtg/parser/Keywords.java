package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Characteristic;
import com.google.common.labs.parse.Parser;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Keyword abilities. */
@Rule("702.1")
final class Keywords {
    static final Parser<KeywordAbility.Simple> SIMPLE = Arrays.stream(KeywordAbility.Simple.values())
            .map(keyword -> opening(keyword.name().toLowerCase(Locale.ROOT).replace('_', ' '))
                    .thenReturn(keyword))
            .collect(Parser.or());

    @Rule("702.14a")
    static final Parser<KeywordAbility> LANDWALK = anyOf(
                    opening("plainswalk").thenReturn(LandType.PLAINS),
                    opening("islandwalk").thenReturn(LandType.ISLAND),
                    opening("swampwalk").thenReturn(LandType.SWAMP),
                    opening("mountainwalk").thenReturn(LandType.MOUNTAIN),
                    opening("forestwalk").thenReturn(LandType.FOREST))
            .map(type -> new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(type)));

    /** What protection is from, which the keyword can say of several qualities: "from black". */
    @Rule("702.16a")
    static final Parser<KeywordAbility.Protection> FROM = phrase("from")
            .then(Parser.<ObjectFilter>anyOf(
                    phrase("each of the exiled card's card types")
                            .thenReturn(new ObjectFilter.SharesWith(Characteristic.CARD_TYPE, new Selection.Exiled())),
                    Nouns.COLOR.map(ObjectFilter.OfColor::new),
                    Nouns.TYPE.map(ObjectFilter.OfType::new)))
            .map(KeywordAbility.Protection::new);

    /** Protection from two qualities is two abilities. */
    @Rule({"702.16a", "702.16g"})
    static final Parser<List<KeywordAbility>> PROTECTION =
            opening("protection").then(Lists.andList(FROM)).map(List::copyOf);

    /** Every keyword ability but protection. */
    static final Parser<List<KeywordAbility>> OTHER =
            Parser.<KeywordAbility>anyOf(LANDWALK, SIMPLE).map(List::of);

    /** One keyword ability, or the several abilities that one use of the keyword stands for. */
    static final Parser<List<KeywordAbility>> KEYWORD = anyOf(PROTECTION, OTHER);

    private Keywords() {}

    static List<KeywordAbility> flatten(List<List<KeywordAbility>> keywords) {
        return keywords.stream().flatMap(List::stream).toList();
    }
}
