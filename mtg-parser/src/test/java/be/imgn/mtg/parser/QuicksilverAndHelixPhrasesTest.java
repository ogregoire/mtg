package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads the flood counters, the two exiled sorcery cards and the abilities of another creature. */
class QuicksilverAndHelixPhrasesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.Subject FIRST = new Selection.Subject(0);
    private static final Selection.FromEvent THAT_PLAYER = new Selection.FromEvent(EventRole.PLAYER);
    private static final Selection.FromEvent THAT_SPELL = new Selection.FromEvent(EventRole.OBJECT);
    private static final Selection.ExiledWith EXILED_WITH_THIS = new Selection.ExiledWith(THIS);
    private static final ObjectFilter LAND = new ObjectFilter.OfType(CardType.LAND);
    private static final ObjectFilter ISLAND = new ObjectFilter.OfSubtype(LandType.ISLAND);
    private static final Objects LANDS = new Objects(Zone.BATTLEFIELD, LAND);
    private static final CounterKind FLOOD = CounterKind.Marker.FLOOD;
    private static final String UPKEEP = "At the beginning of each player's upkeep, ";
    private static final String FLOODS = "that player puts a flood counter on target non-Island land they control"
            + " of their choice. That land is an Island for as long as it has a flood counter on it.";
    private static final String CASTS = "Whenever a player casts a card, ";
    private static final String NAMED = "if it has the same name as one of the cards exiled with this artifact, ";
    private static final String COPY =
            "you may copy the other. If you do, you may cast the copy without paying its mana cost.";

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

    private static void assertParses(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Parsed.class);
    }

    private static void assertFails(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"115.1d", "305.7", "603.3d", "611.2b"})
    void thePlayerOfTheUpkeepChoosesTheLandThatIsAnIslandWhileItHasACounter() {
        var target = new Target(
                Amount.of(1),
                new TargetKind.ChosenBy(
                        THAT_PLAYER,
                        new Objects(
                                Zone.BATTLEFIELD,
                                new ObjectFilter.AllOf(List.of(
                                        new ObjectFilter.Not(ISLAND),
                                        LAND,
                                        new ObjectFilter.ControlledBy(THAT_PLAYER))))));

        assertThat(abilities("Quicksilver Fountain").getFirst())
                .isEqualTo(new Ability.Triggered(
                        new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.EachPlayer(PlayerGroup.ALL)),
                        new Condition.Always(),
                        new Instructions.Plain(
                                List.of(target),
                                List.of(
                                        new Effect.PutCounters(FIRST, Amount.of(1), FLOOD),
                                        new Effect.Apply(
                                                new Continuous.Modify(
                                                        FIRST,
                                                        List.of(new Modification.SetBasicLandTypes(
                                                                Set.of(LandType.ISLAND)))),
                                                new Duration.AsLongAs(new Condition.Matches(
                                                        FIRST, new ObjectFilter.WithCounter(FLOOD))))))));

        assertParses("Artifact", UPKEEP + FLOODS);
        assertFails("Artifact", UPKEEP + FLOODS.replace("of their choice", "of your choice"));
        assertFails("Artifact", UPKEEP + FLOODS.replace("non-Island", "non-Blue"));
        assertFails("Artifact", UPKEEP + FLOODS.replace("is an Island", "is an Elf"));
        assertFails("Artifact", UPKEEP + FLOODS.replace(" on it.", "."));
        assertFails("Artifact", UPKEEP + FLOODS.replace("for as long as", "until"));
        // Without a player that the words are about, nobody is "they".
        assertFails("Artifact", "{T}: Put a flood counter on target land they control of their choice.");
    }

    @Test
    @Rule({"122.1", "603.4", "608.2c"})
    void theCountersAreRemovedFromAllTheLandsThatTheConditionIsAbout() {
        assertThat(abilities("Quicksilver Fountain").getLast())
                .isEqualTo(new Ability.Triggered(
                        new EventPattern.StepBegins(TurnPart.END, new Selection.ActivePlayer()),
                        new Condition.AllMatch(LANDS, ISLAND),
                        Instructions.of(
                                new Effect.RemoveCounters(new Selection.Every(LANDS), new Removed.All(), FLOOD))));

        var end = "At the beginning of each end step, ";
        assertParses(
                "Artifact", end + "if all lands on the battlefield are Islands, remove all flood counters from them.");
        assertFails(
                "Artifact", end + "if all lands on the battlefield are Islands, remove all flood counters from it.");
        assertFails("Artifact", end + "if all lands on the battlefield are blue, remove all flood counters from them.");
        assertFails("Artifact", end + "remove all flood counters from them.");
    }

    @Test
    @Rule({"115.1", "400.1", "601.2c"})
    void twoTargetCardsFromASingleGraveyardAreInOneGraveyard() {
        assertThat(abilities("Spellweaver Helix").getFirst())
                .isEqualTo(new Ability.Triggered(
                        new EventPattern.Enters(THIS),
                        new Condition.Always(),
                        new Instructions.Plain(
                                List.of(new Target(
                                        Amount.of(2),
                                        new TargetKind.InSingleZone(new Objects(
                                                Zone.GRAVEYARD, new ObjectFilter.OfType(CardType.SORCERY))))),
                                List.of(new Effect.May(
                                        YOU, List.of(new Effect.Move(FIRST, new Destination.Exile())))))));

        var enters = "When this artifact enters, you may exile two target sorcery cards ";
        assertParses("Artifact", enters + "from a single graveyard.");
        assertFails("Artifact", enters + "from a single library.");
        assertFails("Artifact", enters + "from single graveyard.");
        assertFails("Artifact", enters + "from a single graveyard you control.");
    }

    @Test
    @Rule({"108.2", "201.2a", "607.3", "707.12"})
    void theOtherIsEachExiledCardButTheOneWithTheNameOfTheCardThatWasCast() {
        var one = new Selection.Chosen(
                YOU,
                Amount.of(1),
                new Objects(
                        Zone.EXILE,
                        new ObjectFilter.AllOf(List.of(
                                EXILED_WITH_THIS, new ObjectFilter.SharesWith(Characteristic.NAME, THAT_SPELL)))));
        var other = new Selection.Every(new Objects(
                Zone.EXILE, new ObjectFilter.AllOf(List.of(EXILED_WITH_THIS, new ObjectFilter.Other(FIRST)))));

        assertThat(abilities("Spellweaver Helix").getLast())
                .isEqualTo(new Ability.Triggered(
                        new EventPattern.SpellCast(ObjectFilter.State.CARD, new Selection.EachPlayer(PlayerGroup.ALL)),
                        new Condition.Matches(
                                THAT_SPELL, new ObjectFilter.SharesWith(Characteristic.NAME, EXILED_WITH_THIS)),
                        new Instructions.Plain(
                                List.of(one),
                                List.of(new Effect.May(
                                        YOU,
                                        List.of(
                                                new Effect.Copy(other),
                                                new Effect.May(
                                                        YOU,
                                                        List.of(new Effect.Cast(
                                                                YOU,
                                                                new Selection.TheCopy(),
                                                                SpellPayment.WITHOUT_MANA_COST)))))))));

        assertParses("Artifact", CASTS + NAMED + COPY);
        // Nothing says which card "the other" is not.
        assertFails("Artifact", CASTS + COPY);
        assertFails("Artifact", CASTS + NAMED + COPY.replace("the other", "the others"));
        assertFails("Artifact", CASTS + NAMED.replace("one of the cards", "the cards") + COPY);
        assertFails("Artifact", CASTS.replace("a card", "a") + NAMED + COPY);
        // "It" must be the spell that was cast.
        assertFails("Artifact", "When this artifact enters, " + NAMED + COPY);
    }

    @Test
    @Rule({"113.3b", "611.2c", "613.1f"})
    void aCreatureGainsAllActivatedAbilitiesOfATargetUntilEndOfTurn() {
        var blue = new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(ManaType.BLUE)))));

        assertThat(abilities("Quicksilver Elemental").getFirst())
                .isEqualTo(new Ability.Activated(
                        blue,
                        new Instructions.Plain(
                                List.of(new Target(
                                        Amount.of(1),
                                        new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE)))),
                                List.of(new Effect.Apply(
                                        new Continuous.Modify(
                                                THIS, List.of(new Modification.GainActivatedAbilities(FIRST))),
                                        Duration.Fixed.UNTIL_END_OF_TURN))),
                        List.of()));

        var gains = "{U}: This creature gains all activated abilities of target creature";
        assertParses("Creature — Elemental", gains + " until end of turn.");
        assertFails("Creature — Elemental", gains + ".");
        assertFails("Creature — Elemental", gains.replace("activated", "triggered") + " until end of turn.");
        assertFails("Creature — Elemental", gains.replace("all activated abilities", "activated abilities") + ".");
    }

    @Test
    @Rule({"602.1a", "609.4b"})
    void blueManaIsSpentAsManaOfAnyColorOnTheAbilitiesOfThisCreature() {
        assertThat(abilities("Quicksilver Elemental").getLast())
                .isEqualTo(new Ability.Static(
                        new Condition.Always(),
                        new Continuous.SpendAsAnyColor(
                                YOU, Set.of(ManaType.BLUE), new ManaUse.ActivationCosts(ObjectFilter.self()))));

        var spend = "You may spend blue mana as though it were mana of any color";
        var on = " to pay the activation costs of this creature's abilities.";
        assertParses("Creature — Elemental", spend + on);
        assertFails("Creature — Elemental", spend + ".");
        assertFails("Creature — Elemental", spend.replace("any color", "any type") + on);
        assertFails("Creature — Elemental", spend.replace("blue mana", "mana") + on);
        assertFails("Creature — Elemental", spend + on.replace("this creature's abilities", "abilities"));
    }
}
