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
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CostChange;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads the phrases that Mirrodin brought: costs and mana that are counted, and damage that a player is dealt. */
class MirrodinPhrasesTest {
    private static final Selection.You YOU = new Selection.You();
    private static final Selection.This THIS = new Selection.This();
    private static final Selection.OfPlayers OPPONENTS = new Selection.EachPlayer(PlayerGroup.OPPONENTS);
    private static final ManaCost ONE = new ManaCost(List.of(new ManaSymbol.Generic(1)));
    private static final CounterKind PLUS_ONE = new CounterKind.PowerToughness(1, 1);
    private static final String CREATURE_LINE = "Creature — Elemental";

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

    private static void assertFails(String typeLine, String text) {
        assertThat(parse(typeLine, text)).isInstanceOf(ParseResult.Failed.class);
    }

    private static List<Effect> effects(WrittenAbility ability) {
        var instructions = switch (ability) {
            case Ability.Spell spell -> spell.instructions();
            case Ability.Triggered triggered -> triggered.instructions();
            case Ability.Activated activated -> activated.instructions();
            default -> throw new AssertionError(ability);
        };
        return ((Instructions.Plain) instructions).effects();
    }

    private static Amount artifactsOf(Selection.OfPlayers players) {
        return new Amount.Count(new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(
                        List.of(new ObjectFilter.OfType(CardType.ARTIFACT), new ObjectFilter.ControlledBy(players)))));
    }

    @Test
    @Rule({"120.1", "603.2c"})
    void readsDamageThatAPlayerIsDealt() {
        var droplet = (Ability.Triggered) abilities("Sun Droplet").getFirst();
        assertThat(droplet.event()).isEqualTo(new EventPattern.IsDealtDamage(new DamageRecipients.Players(YOU)));
        assertThat(effects(droplet))
                .containsExactly(new Effect.PutCounters(THIS, new Amount.EventAmount(), CounterKind.Marker.CHARGE));

        var elemental = (Ability.Triggered) abilities("War Elemental").get(1);
        assertThat(elemental.event())
                .isEqualTo(new EventPattern.IsDealtDamage(new DamageRecipients.Players(OPPONENTS)));
        assertFails(CREATURE_LINE, "Whenever an opponent is damage, put that many +1/+1 counters on this creature.");
        assertFails("Artifact", "Whenever you're dealt, put that many charge counters on this artifact.");
    }

    @Test
    @Rule({"608.2c", "608.2i"})
    void readsWhatHappenedEarlierInTheTurn() {
        var dealt = new EventPattern.IsDealtDamage(new DamageRecipients.Players(OPPONENTS));
        assertThat(effects(abilities("War Elemental").getFirst()))
                .containsExactly(new Effect.If(
                        new Condition.Unless(new Condition.Happened(dealt, Period.THIS_TURN)),
                        List.of(new Effect.Sacrifice(YOU, THIS)),
                        List.of()));
        assertFails(CREATURE_LINE, "When this creature enters, sacrifice it unless an opponent was dealt damage this.");
        assertFails(CREATURE_LINE, "When this creature enters, sacrifice it unless an opponent was dealt damage.");
    }

    @Test
    @Rule({"102.1", "503.1a", "505.1"})
    void tellsEachUpkeepFromEachPlayersUpkeep() {
        var droplet = (Ability.Triggered) abilities("Sun Droplet").get(1);
        assertThat(droplet.event())
                .isEqualTo(new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.ActivePlayer()));
        var karma = (Ability.Triggered) abilities("Karma").getFirst();
        assertThat(karma.event())
                .isEqualTo(new EventPattern.StepBegins(TurnPart.UPKEEP, new Selection.EachPlayer(PlayerGroup.ALL)));

        var urn = (Ability.Triggered) abilities("Blinkmoth Urn").getFirst();
        assertThat(urn.event())
                .isEqualTo(
                        new EventPattern.PhaseBegins(Phase.PRECOMBAT_MAIN, new Selection.EachPlayer(PlayerGroup.ALL)));
        assertFails("Artifact", "At the beginning of each player's first phase, draw a card.");
        assertFails("Artifact", "At the beginning of each, draw a card.");
    }

    @Test
    @Rule({"106.4", "608.2h"})
    void readsManaThatIsCounted() {
        var player = new Selection.FromEvent(EventRole.PLAYER);
        assertThat(effects(abilities("Blinkmoth Urn").getFirst()))
                .containsExactly(new Effect.AddMana(
                        player,
                        new ProducedMana.ForEach(
                                artifactsOf(player), new ProducedMana.Symbols(List.of(ManaType.COLORLESS)))));
        assertThat(effects(abilities("Viridian Joiner").getFirst()))
                .containsExactly(new Effect.AddMana(
                        YOU,
                        new ProducedMana.AmountOf(
                                new Amount.StatOf(Stat.POWER, THIS),
                                new ProducedMana.Symbols(List.of(ManaType.GREEN)))));
        assertFails(CREATURE_LINE, "{T}: Add an amount of {G} equal to this creature's.");
        assertFails(CREATURE_LINE, "{T}: Add an amount of equal to this creature's power.");
        assertFails(CREATURE_LINE, "{T}: Add an amount {G} equal to this creature's power.");
    }

    @Test
    @Rule({"118.1", "508.1h", "509.1d", "608.2h"})
    void readsACostThatIsCounted() {
        var perCounter = new Cost(
                List.of(new CostComponent.ForEach(new Amount.CountersOn(THIS, PLUS_ONE), new CostComponent.Mana(ONE))));
        var unless = new Condition.Unless(new Condition.Pays(YOU, perCounter));
        assertThat(abilities("Myr Prototype").get(1))
                .isEqualTo(new Ability.Static(
                        new Condition.Always(),
                        List.of(new Continuous.CantAttack(THIS, unless), new Continuous.CantBlock(THIS, unless))));
        assertFails(CREATURE_LINE, "This creature can't attack or block unless you pay {1} for each +1/+1 counter.");
        assertFails(CREATURE_LINE, "This creature can't attack or block unless you pay for each +1/+1 counter on it.");

        var target = new Selection.Subject(0);
        var perArtifact = new Cost(List.of(new CostComponent.ForEach(artifactsOf(YOU), new CostComponent.Mana(ONE))));
        assertThat(effects(abilities("Override").getFirst()))
                .containsExactly(new Effect.If(
                        new Condition.Unless(new Condition.Pays(new Selection.ControllerOf(target), perArtifact)),
                        List.of(new Effect.Counter(target)),
                        List.of()));
        assertFails("Instant", "Counter target spell unless its controller pays {1} for each artifact you.");
    }

    @Test
    @Rule({"601.2f", "118.7"})
    void readsASpellThatCostsMoreForEachPermanent() {
        var hum = (Ability.Static) abilities("Hum of the Radix").getFirst();
        assertThat(hum.effects()).hasSize(1);
        var more = (Continuous.CostMore) hum.effects().getFirst();
        assertThat(more.mana())
                .isEqualTo(
                        new CostChange.ForEach(artifactsOf(new Selection.ControllerOf(new Selection.Each.It())), ONE));
        assertFails("Enchantment", "Each artifact spell costs {1} more to cast for each artifact its controller.");
        assertFails("Enchantment", "Each artifact spell costs {1} more to cast for each its controller controls.");
    }

    @Test
    @Rule({"303.4a", "702.5a"})
    void anEnchantedPermanentIsOfAKindThatTheAuraEnchants() {
        assertThat(parse("Enchantment — Aura", "Enchant creature or Vehicle\nEnchanted creature gets +1/+1."))
                .isInstanceOf(ParseResult.Parsed.class);
        assertFails("Enchantment — Aura", "Enchant creature or Vehicle\nEnchanted land gets +1/+1.");
        assertFails("Enchantment — Aura", "Enchant artifact creature\nEnchanted creature gets +1/+1.");
    }

    @Test
    @Rule({"110.1", "701.26b"})
    void untappingItIsNotAboutTheSpellThatWasCast() {
        var text =
                "Whenever you cast an instant or sorcery spell, this creature gets +1/+1 until end of turn. Untap it.";
        var result = parse(CREATURE_LINE, text);
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        var abilities = ((Layout.Normal)
                        ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities();
        assertThat(effects(abilities.getFirst()).getLast()).isEqualTo(new Effect.Untap(THIS));
        assertFails(CREATURE_LINE, "Whenever you cast an instant or sorcery spell, you gain 1 life. Untap.");
    }

    @Test
    @Rule({"603.2e", "701.26b"})
    void readsAPermanentThatBecomesUntapped() {
        var orb = (Ability.Triggered) abilities("Mesmeric Orb").getFirst();
        assertThat(orb.event()).isEqualTo(new EventPattern.BecomesUntapped(new ObjectFilter.Any()));
        assertThat(effects(orb))
                .containsExactly(new Effect.Mill(
                        new Selection.ControllerOf(new Selection.FromEvent(EventRole.OBJECT)), Amount.of(1)));
        assertFails("Artifact", "Whenever a permanent becomes, that permanent's controller mills a card.");
        assertFails("Artifact", "Whenever a permanent untapped, that permanent's controller mills a card.");
    }

    @Test
    @Rule({"201.2", "201.3"})
    void readsTheNameOfACard() {
        var groffskithur = (Ability.Triggered) abilities("Groffskithur").getFirst();
        assertThat(((Instructions.Plain) groffskithur.instructions()).subjects())
                .containsExactly(new Target(
                        Amount.of(1),
                        new Objects(
                                new PlayerZone.Graveyard(YOU), new ObjectFilter.WithName(new Named("Groffskithur")))));
        var blocked = "Whenever this creature becomes blocked, you may return target card ";
        assertFails(CREATURE_LINE, blocked + "named from your graveyard to your hand.");
        assertFails(CREATURE_LINE, blocked + "Groffskithur from your graveyard to your hand.");
        assertFails(CREATURE_LINE, blocked + "named lower case from your graveyard to your hand.");
    }
}
