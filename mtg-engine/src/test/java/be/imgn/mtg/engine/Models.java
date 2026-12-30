package be.imgn.mtg.engine;

import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Face;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Cards for the tests of the engine. */
final class Models {
    static final PrintedCost FREE = new PrintedCost.Mana(new ManaCost(List.of()));
    private static final PrintedCost GREEN_COST = new PrintedCost.Mana(
            new ManaCost(List.of(new ManaSymbol.Generic(1), new ManaSymbol.Typed(ManaType.GREEN))));

    private Models() {}

    static Nature creature(int power, int toughness, WrittenAbility... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                new Stats.Creature(new PrintedNumber.Fixed(power), new PrintedNumber.Fixed(toughness)),
                abilities);
    }

    static Nature starCreature(WrittenAbility... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                new Stats.Creature(new PrintedNumber.Star(), new PrintedNumber.Star()),
                abilities);
    }

    static Nature basicLand(LandType type) {
        return land(Set.of(Supertype.BASIC), Set.of(type));
    }

    static Nature land(Set<Supertype> supertypes, Set<LandType> types, WrittenAbility... abilities) {
        return card(
                new PrintedCost.None(),
                new TypeLine(supertypes, Set.of(CardType.LAND), Set.copyOf(types)),
                new Stats.None(),
                abilities);
    }

    static Nature enchantment(WrittenAbility... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.ENCHANTMENT), Set.of()),
                new Stats.None(),
                abilities);
    }

    /** An instant without targets that costs {0}. */
    static Nature instant(Effect... effects) {
        return instant(Instructions.of(effects));
    }

    static Nature instant(Instructions instructions) {
        return free(CardType.INSTANT, Set.of(), new Ability.Spell(instructions));
    }

    static Nature sorcery(Effect... effects) {
        return free(CardType.SORCERY, Set.of(), new Ability.Spell(Instructions.of(effects)));
    }

    static Nature artifact(WrittenAbility... abilities) {
        return free(CardType.ARTIFACT, Set.of(), abilities);
    }

    static Nature aura(ObjectFilter enchanted, WrittenAbility... abilities) {
        var enchant = new KeywordAbility.Enchant(new TargetKind.OneObject(new Objects(Zone.BATTLEFIELD, enchanted)));
        var all = new ArrayList<WrittenAbility>(List.of(abilities));
        all.add(enchant);
        return free(CardType.ENCHANTMENT, Set.of(EnchantmentType.AURA), all.toArray(WrittenAbility[]::new));
    }

    static Nature legend(int power, int toughness) {
        return card(
                FREE,
                new TypeLine(Set.of(Supertype.LEGENDARY), Set.of(CardType.CREATURE), Set.of()),
                new Stats.Creature(new PrintedNumber.Fixed(power), new PrintedNumber.Fixed(toughness)));
    }

    private static Nature free(CardType type, Set<Subtype> subtypes, WrittenAbility... abilities) {
        return card(FREE, new TypeLine(Set.of(), Set.of(type), subtypes), new Stats.None(), abilities);
    }

    static Nature card(PrintedCost cost, TypeLine types, Stats stats, WrittenAbility... abilities) {
        var face = new Face(new Named("Test Card"), cost, Set.of(), types, stats, List.of(abilities));
        return new Nature.Card(new CardId(0), new CardDefinition(new Layout.Normal(face)));
    }

    static Selection.OfObjects permanents(ObjectFilter... filters) {
        return new Selection.Every(new Objects(Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(filters))));
    }

    static ObjectFilter self() {
        return ObjectFilter.self();
    }

    static ObjectFilter type(CardType type) {
        return new ObjectFilter.OfType(type);
    }

    static Ability always(Selection.OfObjects objects, Modification... modifications) {
        return new Ability.Static(new Condition.Always(), new Continuous.Modify(objects, List.of(modifications)));
    }
}
