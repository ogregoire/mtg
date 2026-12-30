package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Tests the parts of the grammar on their own. */
class GrammarTest {
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);

    private static <T> T parse(Parser<T> parser, String text) {
        return parser.parseSkipping(character -> character == ' ', text);
    }

    private static ObjectFilter all(ObjectFilter... filters) {
        return new ObjectFilter.AllOf(List.of(filters));
    }

    @Test
    @Rule("107.4")
    void manaSymbols() {
        assertThat(parse(Symbols.MANA_COST, "{X}{10}{W}{C}{W/U}{C/B}{2/R}{G/P}{R/W/P}{S}")
                        .symbols())
                .containsExactly(
                        ManaSymbol.Special.X,
                        new ManaSymbol.Generic(10),
                        ManaType.WHITE,
                        ManaType.COLORLESS,
                        ManaSymbol.Hybrid.WHITE_OR_BLUE,
                        ManaSymbol.MonocoloredHybrid.COLORLESS_OR_BLACK,
                        ManaSymbol.MonocoloredHybrid.TWO_OR_RED,
                        ManaSymbol.Phyrexian.PHYREXIAN_GREEN,
                        ManaSymbol.Phyrexian.PHYREXIAN_RED_OR_WHITE,
                        ManaSymbol.Special.SNOW_MANA);
    }

    @Test
    @Rule({"107.4", "107.4e", "107.4f"})
    void knowsOnlyTheSymbolsOfTheRules() {
        var colors = List.of("W", "U", "B", "R", "G");
        var pairs = List.of("W/U", "W/B", "U/B", "U/R", "B/R", "B/G", "R/G", "R/W", "G/W", "G/U");
        var symbols = Stream.of(
                        colors.stream(),
                        pairs.stream(),
                        colors.stream().map("2/"::concat),
                        colors.stream().map("C/"::concat),
                        Stream.concat(colors.stream(), pairs.stream()).map(symbol -> symbol + "/P"))
                .flatMap(symbol -> symbol)
                .map("{%s}"::formatted)
                .toList();

        assertThat(symbols.stream().map(symbol -> parse(Symbols.MANA_SYMBOL, symbol)))
                .hasSize(40)
                .doesNotHaveDuplicates();
        assertThat(List.of("{U/W}", "{3/W}", "{W/W}", "{W/C}", "{W/R/P}", "{C/P}"))
                .allSatisfy(symbol -> assertThatThrownBy(() -> parse(Symbols.MANA_SYMBOL, symbol))
                        .isInstanceOf(Parser.ParseException.class));
    }

    @Test
    @Rule({"205.1", "205.3b"})
    void typeLines() {
        assertThat(parse(Types.TYPE_LINE, "Legendary Snow Artifact Creature — Time Lord Assembly-Worker"))
                .isEqualTo(new TypeLine(
                        Set.of(Supertype.LEGENDARY, Supertype.SNOW),
                        Set.of(CardType.ARTIFACT, CardType.CREATURE),
                        Set.of(CreatureType.TIME_LORD, CreatureType.ASSEMBLY_WORKER)));
        assertThat(parse(Types.TYPE_LINE, "Land — Urza's Power-Plant").subtypes())
                .containsExactlyInAnyOrder(LandType.URZAS, LandType.POWER_PLANT);
        assertThatThrownBy(() -> parse(Types.TYPE_LINE, "Creature — Unknown"))
                .isInstanceOf(Parser.ParseException.class);
    }

    @Test
    @Rule("205.3m")
    void pluralSubtypes() {
        assertThat(parse(Nouns.PERMANENT, "Elves")).isEqualTo(new ObjectFilter.OfSubtype(CreatureType.ELF));
        assertThat(parse(Nouns.PERMANENT, "Plains")).isEqualTo(new ObjectFilter.OfSubtype(LandType.PLAINS));
        assertThat(parse(Nouns.PERMANENT, "Goblins")).isEqualTo(new ObjectFilter.OfSubtype(CreatureType.GOBLIN));
    }

    @Test
    @Rule("109.2")
    void permanents() {
        assertThat(parse(Nouns.PERMANENT, "nonartifact, nonblack creature with power 2 or less you control"))
                .isEqualTo(all(
                        new ObjectFilter.Not(new ObjectFilter.OfType(CardType.ARTIFACT)),
                        new ObjectFilter.Not(new ObjectFilter.OfColor(Color.BLACK)),
                        CREATURE,
                        new ObjectFilter.WithStat(Stat.POWER, Comparison.AT_MOST, Amount.of(2)),
                        new ObjectFilter.ControlledBy(new Selection.You())));
        assertThat(parse(Nouns.PERMANENT, "artifact creature or land"))
                .isEqualTo(new ObjectFilter.AnyOf(List.of(
                        all(new ObjectFilter.OfType(CardType.ARTIFACT), CREATURE),
                        new ObjectFilter.OfType(CardType.LAND))));
    }

    @Test
    @Rule({"109.2a", "109.2b"})
    void cardsAndSpells() {
        assertThat(parse(Nouns.NOUN, "creature card from your graveyard"))
                .isEqualTo(new Noun(CREATURE, new PlayerZone.Graveyard(new Selection.You())));
        assertThat(parse(Nouns.NOUN, "blue spell"))
                .isEqualTo(new Noun(all(ObjectFilter.State.SPELL, new ObjectFilter.OfColor(Color.BLUE)), Zone.STACK));
        assertThat(parse(Nouns.CARD, "noncreature, nonland card"))
                .isEqualTo(all(
                        new ObjectFilter.Not(CREATURE), new ObjectFilter.Not(new ObjectFilter.OfType(CardType.LAND))));
        assertThatThrownBy(() -> parse(Nouns.NOUN, "creature card")).isInstanceOf(Parser.ParseException.class);
    }

    @Test
    @Rule({"702.1", "702.14a", "702.16g"})
    void keywords() {
        assertThat(parse(Keywords.KEYWORD, "First strike")).containsExactly(KeywordAbility.Simple.FIRST_STRIKE);
        assertThat(parse(Keywords.KEYWORD, "islandwalk"))
                .containsExactly(new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(LandType.ISLAND)));
        assertThat(parse(Keywords.KEYWORD, "Protection from black and from red"))
                .containsExactly(
                        new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.BLACK)),
                        new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.RED)));
    }

    @Test
    @Rule("602.1a")
    void costs() {
        assertThat(parse(Costs.COST, "{T}, Pay 2 life, Discard a land card, Sacrifice two Forests")
                        .in(new Scope())
                        .components())
                .containsExactly(
                        new CostComponent.Tap(new Selection.This()),
                        new CostComponent.PayLife(Amount.of(2)),
                        new CostComponent.Discard(new Selection.Chosen(
                                new Selection.You(),
                                Amount.of(1),
                                new Objects(
                                        new PlayerZone.Hand(new Selection.You()),
                                        new ObjectFilter.OfType(CardType.LAND)))),
                        new CostComponent.Sacrifice(new Selection.Chosen(
                                new Selection.You(),
                                Amount.of(2),
                                new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfSubtype(LandType.FOREST)))));
    }

    @Test
    @Rule({"603.1", "603.2b", "700.4"})
    void triggers() {
        assertThat(parse(Events.TRIGGER, "Whenever a creature you control dies").in(new Scope()))
                .isEqualTo(EventPattern.dies(all(CREATURE, new ObjectFilter.ControlledBy(new Selection.You()))));
        assertThat(parse(Events.TRIGGER, "At the beginning of your upkeep").in(new Scope()))
                .isEqualTo(new EventPattern.TurnPartBegins(TurnPart.UPKEEP, new Selection.You()));
    }

    @Test
    @Rule("613.4c")
    void changes() {
        assertThat(parse(Changes.CHANGES, "gets +2/-1 and gains trample"))
                .containsExactly(
                        new Modification.AddPowerAndToughness(Size.of(Amount.of(2), Amount.of(-1))),
                        new Modification.GainAbility(KeywordAbility.Simple.TRAMPLE));
    }
}
