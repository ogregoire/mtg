package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.digits;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;

/** The descriptions of tokens. */
@Rule("111.3")
final class TokenTexts {
    /** The size of a token, in numbers or as "X/X", where X is what the spell or ability says it is. */
    @Rule({"107.3", "208.1"})
    static final Parser<Stats> SIZE = Parser.anyOf(
            sequence(
                    digits().map(TokenTexts::number),
                    string("/").then(digits()).map(TokenTexts::number),
                    Stats.Creature::new),
            phrase("X/X").thenReturn(new Stats.Creature(new PrintedNumber.X(), new PrintedNumber.X())));

    /** One or more colors, or "colorless". */
    @Rule("105.2")
    static final Parser<Set<Color>> COLORS = Parser.anyOf(
            phrase("colorless").thenReturn(Set.of()), Lists.andList(Nouns.COLOR).map(Sets::setCopy));

    @Rule({"702.1", "111.3"})
    static final Parser<List<WrittenAbility>> KEYWORDS =
            phrase("with").then(Lists.andList(Keywords.KEYWORD)).map(all -> List.copyOf(Keywords.flatten(all)));

    /** A creature token, as in "4/4 red Bird creature token with flying". */
    static final Parser<TokenDefinition> CREATURE = sequence(
                    SIZE,
                    COLORS,
                    Types.SUBTYPE.atLeastOnce(),
                    phrase("artifact")
                            .thenReturn(Sets.set(CardType.ARTIFACT, CardType.CREATURE))
                            .orElse(Set.of(CardType.CREATURE))
                            .followedBy(phrase("creature"))
                            .followedBy(phrase("tokens", "token")),
                    (size, colors, subtypes, types) -> token(size, colors, types, subtypes))
            .optionallyFollowedBy(
                    KEYWORDS,
                    (token, abilities) ->
                            new TokenDefinition(token.name(), token.colors(), token.types(), token.stats(), abilities));

    private TokenTexts() {}

    private static PrintedNumber number(String digits) {
        return new PrintedNumber.Fixed(Integer.parseInt(digits));
    }

    @Rule("111.4")
    private static TokenDefinition token(Stats size, Set<Color> colors, Set<CardType> types, List<Subtype> subtypes) {
        return new TokenDefinition(
                new TokenName.FromSubtypes(),
                colors,
                new TypeLine(Set.of(), types, Sets.setCopy(subtypes)),
                size,
                List.of());
    }
}
