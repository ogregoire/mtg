package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.AdditionalCost;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads the words of Equipment, and the costs that a text adds or lets a player choose. */
class EquipmentAndCostsTest {
    private static final ObjectFilter EQUIPMENT = new ObjectFilter.OfSubtype(ArtifactType.EQUIPMENT);
    private static final String EQUIPMENT_LINE = "Artifact — Equipment";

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

    private static Cost mana(ManaSymbol... symbols) {
        return new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(symbols)))));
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

    private static Selection.OfObjects attachedTo(Selection.OfObjects object) {
        return new Selection.Every(new Objects(
                Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(EQUIPMENT, new ObjectFilter.AttachedTo(object)))));
    }

    @Test
    @Rule({"301.5a", "702.6a"})
    void readsEquipWithManaOrAnotherCost() {
        assertThat(abilities("Bonesplitter").getLast())
                .isEqualTo(new KeywordAbility.Equip(mana(new ManaSymbol.Generic(1))));
        assertThat(abilities("Nightmare Lash").getLast())
                .isEqualTo(new KeywordAbility.Equip(new Cost(List.of(new CostComponent.PayLife(Amount.of(3))))));
        assertThat(parse(EQUIPMENT_LINE, "Equip")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse(EQUIPMENT_LINE, "Equip—Pay 3 life")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"301.5a", "303.4b"})
    void equippedIsNotEnchanted() {
        var bonus = (Ability.Static) abilities("Bonesplitter").getFirst();
        assertThat(((Continuous.Modify) bonus.effects().getFirst()).objects()).isEqualTo(new Selection.Equipped());
        var aura = (Ability.Static) abilities("Holy Strength").getLast();
        assertThat(((Continuous.Modify) aura.effects().getFirst()).objects()).isEqualTo(new Selection.Enchanted());
        assertThat(parse(EQUIPMENT_LINE, "Equipped land gets +2/+0.")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Artifact", "Equipped creature gets +2/+0.")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule("301.5a")
    void readsWhetherACreatureIsEquipped() {
        var cub = (Ability.Static) abilities("Skyhunter Cub").getFirst();
        assertThat(cub.condition()).isEqualTo(new Condition.IsEquipped(new Selection.This()));
        assertThat(((Continuous.Modify) cub.effects().getFirst()).objects()).isEqualTo(new Selection.This());
        assertThat(parse("Creature — Cat", "As long as this creature is equipped, gets +1/+1."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Creature — Cat", "As long as you control a creature, it gets +1/+1."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"301.5a", "613.4c"})
    void countsWhatIsAttachedToTheObjectThatChanges() {
        var punisher = (Ability.Static) abilities("Loxodon Punisher").getFirst();
        var gauntlets = (Ability.Static) abilities("Golem-Skin Gauntlets").getFirst();
        assertThat(count(punisher)).isEqualTo(new Amount.Count(attached(new Selection.This())));
        assertThat(count(gauntlets)).isEqualTo(new Amount.Count(attached(new Selection.Equipped())));
        assertThat(parse("Creature — Cat", "This creature gets +2/+2 for each Equipment attached."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    private static Amount count(Ability.Static ability) {
        var modify = (Continuous.Modify) ability.effects().getFirst();
        return ((Modification.ForEach) modify.modifications().getFirst()).count();
    }

    private static Objects attached(Selection.OfObjects object) {
        return ((Selection.Every) attachedTo(object)).objects();
    }

    @Test
    @Rule({"701.3a", "701.3d"})
    void readsAttachingAndUnattaching() {
        assertThat(effects(abilities("Vulshok Battlemaster").getLast()))
                .containsExactly(new Effect.Attach(
                        new Selection.Every(new Objects(Zone.BATTLEFIELD, EQUIPMENT)), new Selection.This()));
        assertThat(effects(abilities("Disarm").getFirst()))
                .containsExactly(new Effect.Unattach(attachedTo(new Selection.Subject(0))));
        assertThat(effects(abilities("Soul Nova").getFirst()))
                .containsExactly(new Effect.Move(
                        new Selection.Together(List.of(new Selection.Subject(0), attachedTo(new Selection.Subject(0)))),
                        new Destination.Exile()));
        assertThat(parse("Instant", "Unattach all Equipment target creature.")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Instant", "Attach all Equipment on the battlefield.")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"509.1b", "608.2k"})
    void readsWhatEquipmentSaysAboutItsCreature() {
        var horns = (Ability.Static) abilities("Vorrac Battlehorns").getFirst();
        assertThat(horns.effects().getLast())
                .isEqualTo(new Continuous.CantBeBlocked(new Selection.Equipped(), new Blockers.MoreThan(Amount.of(1))));
        assertThat(effects(abilities("Dead-Iron Sledge").getFirst()))
                .containsExactly(new Effect.Destroy(new Selection.Together(List.of(
                        new Selection.FromEvent(EventRole.OBJECT),
                        new Selection.FromEvent(EventRole.OTHER_CREATURE)))));
        assertThat(effects(abilities("Sword of Kaldra").get(1)))
                .containsExactly(new Effect.Move(new Selection.FromEvent(EventRole.OBJECT), new Destination.Exile()));
        assertThat(effects(abilities("Worldslayer").getFirst()))
                .containsExactly(new Effect.Destroy(new Selection.Every(
                        new Objects(Zone.BATTLEFIELD, new ObjectFilter.Other(new Selection.This())))));
        assertThat(parse("Creature — Cat", "Whenever a creature deals damage to a creature, exile that creature."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Creature — Cat", "When this creature enters, destroy both creatures."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"113.1a", "613.1f"})
    void readsAnAbilityBetweenQuotes() {
        var longbow = (Ability.Static) abilities("Viridian Longbow").getFirst();
        var granted = ((Continuous.Modify) longbow.effects().getFirst())
                .modifications()
                .getFirst();
        assertThat(granted).isInstanceOf(Modification.GainAbility.class);
        var ability = (Ability.Activated) ((Modification.GainAbility) granted).ability();
        assertThat(ability.cost()).isEqualTo(new Cost(List.of(new CostComponent.Tap(new Selection.This()))));
        assertThat(parse(EQUIPMENT_LINE, "Equipped creature has \"{T}: This creature deals 1 damage to any target.\"."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse(EQUIPMENT_LINE, "Equipped creature has \"{T}: This creature deals 1 damage to any target\""))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"702.41a", "702.42a"})
    void readsAffinityAndEntwine() {
        assertThat(abilities("Frogmite"))
                .containsExactly(new KeywordAbility.Affinity(new ObjectFilter.OfType(CardType.ARTIFACT)));
        assertThat(abilities("Thoughtcast").getFirst())
                .isEqualTo(new KeywordAbility.Affinity(new ObjectFilter.OfType(CardType.ARTIFACT)));
        assertThat(abilities("Dream's Grip").getLast())
                .isEqualTo(new KeywordAbility.Entwine(mana(new ManaSymbol.Generic(1))));
        assertThat(abilities("Solar Tide").getLast())
                .isEqualTo(new KeywordAbility.Entwine(new Cost(List.of(new CostComponent.Sacrifice(new Selection.Chosen(
                        new Selection.You(),
                        Amount.of(2),
                        new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.LAND))))))));
        assertThat(parse("Sorcery", "Affinity artifacts\nDraw two cards.")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Sorcery", "Draw two cards.\nEntwine")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"118.8", "608.2k"})
    void readsAnAdditionalCostAndWhatWasSacrificedForIt() {
        var sacrifice = new Cost(List.of(new CostComponent.Sacrifice(new Selection.Chosen(
                new Selection.You(),
                Amount.of(1),
                new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.ARTIFACT))))));
        assertThat(abilities("Forge Armor").getFirst()).isEqualTo(new AdditionalCost(sacrifice));
        assertThat(effects(abilities("Forge Armor").getLast()))
                .containsExactly(new Effect.PutCounters(
                        new Selection.Subject(0),
                        new Amount.StatOf(Stat.MANA_VALUE, new Selection.Sacrificed()),
                        new CounterKind.PowerToughness(1, 1)));
        assertThat(parse("Instant", "As an additional cost, sacrifice an artifact.\nDraw a card."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse(
                        "Instant",
                        "Put two +1/+1 counters on target creature, where X is the sacrificed artifact's mana"
                                + " value."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"601.2b", "602.2b"})
    void readsAChoiceBetweenCosts() {
        var tap = new CostComponent.Tap(new Selection.This());
        var either = new CostComponent.Either(List.of(
                new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(3)))), tap)),
                new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(ManaType.RED))), tap))));
        assertThat(((Ability.Activated) abilities("Granite Shard").getFirst()).cost())
                .isEqualTo(new Cost(List.of(either)));
        assertThat(parse("Artifact", "{3}, {T} or: Draw a card.")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"118.12a", "305.2", "508.1d", "608.2d"})
    void readsTheOtherPhrasesOfTheseCards() {
        var pays = new Condition.Pays(
                new Selection.ControllerOf(new Selection.Subject(0)), mana(new ManaSymbol.Generic(1)));
        assertThat(effects(abilities("Crystal Shard").getFirst()).getFirst())
                .isInstanceOfSatisfying(
                        Effect.If.class,
                        unless -> assertThat(unless.condition()).isEqualTo(new Condition.Unless(pays)));
        assertThat(effects(abilities("Mask of Memory").getFirst()).getFirst())
                .isInstanceOfSatisfying(
                        Effect.May.class, may -> assertThat(may.effects()).hasSize(2));
        assertThat(parse("Sorcery", "You may draw two cards. If you, discard a card."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Sorcery", "You may play up two additional lands this turn."))
                .isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Sorcery", "Creatures target player controls attack if able."))
                .isInstanceOf(ParseResult.Failed.class);
    }
}
