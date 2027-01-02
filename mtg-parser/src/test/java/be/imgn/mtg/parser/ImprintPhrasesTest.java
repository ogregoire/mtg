package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CreatedToken;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads what the imprint cards do with the card that they exiled. */
class ImprintPhrasesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Exiled EXILED = new Selection.Exiled();
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);
    private static final String ARTIFACT = "Artifact";
    private static final String ENTERS =
            "Imprint — When this artifact enters, you may exile target card from a graveyard.\n";

    private static List<WrittenAbility> abilities(String card) {
        var result = new CardParser().parse(Fixtures.card(card));
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return ((Layout.Normal) ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities();
    }

    private static ParseResult parse(String typeLine, String text) {
        var face = new FaceData("Test Card", "", typeLine, text, null, null, null, null, List.of());
        return new CardParser().parse(new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face)));
    }

    private static void assertFails(String text) {
        assertThat(parse(ARTIFACT, ENTERS + text)).isInstanceOf(ParseResult.Failed.class);
    }

    private static List<Effect> effects(WrittenAbility ability) {
        var instructions = switch (ability) {
            case Ability.Triggered triggered -> triggered.instructions();
            case Ability.Activated activated -> activated.instructions();
            default -> throw new AssertionError(ability);
        };
        return ((Instructions.Plain) instructions).effects();
    }

    private static ObjectFilter shares(Characteristic characteristic) {
        return new ObjectFilter.SharesWith(characteristic, EXILED);
    }

    @Test
    @Rule({"607.2a", "702.16a"})
    void protectionFromEachCardTypeOfTheExiledCard() {
        assertThat(abilities("Mirror Golem").get(1))
                .isEqualTo(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.Modify(
                                THIS,
                                List.of(new Modification.GainAbility(
                                        new KeywordAbility.Protection(shares(Characteristic.CARD_TYPE)))))));
        assertFails("This artifact has protection from each of the exiled card's colors.");
    }

    @Test
    @Rule({"609.7a", "615.1a"})
    void aSourceOfYourChoiceThatSharesAColorWithTheExiledCard() {
        assertThat(effects(abilities("Mourner's Shield").get(1)).getFirst())
                .isEqualTo(new Effect.ChooseSource(YOU, shares(Characteristic.COLOR)));
        assertFails("{2}, {T}: Prevent all damage that would be dealt this turn by a source of your choice that"
                + " shares a name with the exiled card.");
    }

    @Test
    @Rule({"106.12a", "201.2a"})
    void aLandWithTheSameNameAsTheExiledCardAddsManaOfATypeThatItProduced() {
        var ability = (Ability.Triggered) abilities("Extraplanar Lens").get(1);
        var land = new Selection.FromEvent(EventRole.OBJECT);

        assertThat(ability.event())
                .isEqualTo(new EventPattern.TappedForMana(
                        new ObjectFilter.AllOf(
                                List.of(new ObjectFilter.OfType(CardType.LAND), shares(Characteristic.NAME))),
                        new Selection.EachPlayer(PlayerGroup.ALL)));
        assertThat(effects(ability))
                .containsExactly(new Effect.AddMana(
                        new Selection.ControllerOf(land), new ProducedMana.AnyTypeProducedBy(Amount.of(1), land)));
        assertFails("Whenever a land with the same color as the exiled card is tapped for mana, its controller adds"
                + " one mana of any type that land produced.");
    }

    @Test
    @Rule({"109.3", "202.3"})
    void aSpellThatSharesAColorOrManaValueWithTheExiledCard() {
        var abilities = abilities("Thought Prison");
        var cast = (Ability.Triggered) abilities.get(1);

        assertThat(cast.event())
                .isEqualTo(new EventPattern.SpellCast(
                        new ObjectFilter.AnyOf(
                                List.of(shares(Characteristic.COLOR), shares(Characteristic.MANA_VALUE))),
                        new Selection.EachPlayer(PlayerGroup.ALL)));
        assertThat(effects(abilities.getFirst()).getFirst())
                .isInstanceOfSatisfying(
                        Effect.May.class,
                        may -> assertThat(may.effects().getLast())
                                .isEqualTo(new Effect.Move(new Selection.ChosenCards(), new Destination.Exile())));
        assertFails("Whenever a player casts a spell that shares a color or power with the exiled card, this"
                + " artifact deals 2 damage to that player.");
    }

    @Test
    @Rule({"205.1b", "607.2a"})
    void thePowerToughnessAndCreatureTypesOfTheLastCreatureCardExiledWithIt() {
        var exiled = new Selection.ExiledWith(THIS);

        assertThat(abilities("Duplicant").get(1))
                .isEqualTo(new Ability.Static(
                        new Condition.Exists(
                                new Objects(Zone.EXILE, new ObjectFilter.AllOf(List.of(exiled, CREATURE)))),
                        new Continuous.Modify(
                                THIS,
                                List.of(
                                        new Modification.HaveCharacteristics(
                                                List.of(
                                                        Characteristic.POWER,
                                                        Characteristic.TOUGHNESS,
                                                        Characteristic.CREATURE_TYPE),
                                                new Selection.LastExiled(new Objects(
                                                        Zone.EXILE,
                                                        new ObjectFilter.AllOf(List.of(CREATURE, exiled))))),
                                        new Modification.AddSubtypes(Set.of(CreatureType.SHAPESHIFTER))))));
        assertFails("As long as a card exiled with this artifact is a creature card, this artifact has the power,"
                + " toughness, and loyalty of the last creature card exiled with it.");
        assertFails("As long as a card exiled with this artifact is a creature card, this artifact has the power"
                + " of the first creature card exiled with it.");
    }

    @Test
    @Rule({"107.3c", "707.2"})
    void aTokenThatIsACopyOfTheExiledCardForXThatIsItsManaValue() {
        assertThat(effects(abilities("Soul Foundry").get(1)))
                .containsExactly(
                        new Effect.CreateTokens(YOU, Amount.of(1), new CreatedToken.CopyOf(EXILED)),
                        new Effect.XIs(new Amount.StatOf(Stat.MANA_VALUE, EXILED)));
        assertFails("{X}, {T}: Create a token that's a copy of the exiled card. X is the color of that card.");
        assertFails("{X}, {T}: Create a token that's a copy. X is the mana value of that card.");
    }

    @Test
    @Rule({"118.9", "707.12"})
    void copyingTheExiledCardAndCastingTheCopyWithoutPayingItsManaCost() {
        var cast = new Effect.Cast(YOU, new Selection.TheCopy(), SpellPayment.WITHOUT_MANA_COST);

        assertThat(effects(abilities("Isochron Scepter").get(1)))
                .containsExactly(
                        new Effect.May(YOU, List.of(new Effect.Copy(EXILED), new Effect.May(YOU, List.of(cast)))));
        assertFails("{2}, {T}: You may cast the copy without paying its mana cost.");
        assertFails("{2}, {T}: You may copy the exiled card. If you do, you may cast the copy without paying.");
    }
}
