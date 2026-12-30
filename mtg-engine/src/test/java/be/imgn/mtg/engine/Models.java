package be.imgn.mtg.engine;

import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Face;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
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
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.Set;

/** Cards for the tests of the engine. */
final class Models {
    private static final PrintedCost GREEN_COST = new PrintedCost.Mana(
            new ManaCost(List.of(new ManaSymbol.Generic(1), new ManaSymbol.Typed(ManaType.GREEN))));

    private Models() {}

    static Nature creature(int power, int toughness, Ability... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                new Stats.Creature(new PrintedNumber.Fixed(power), new PrintedNumber.Fixed(toughness)),
                abilities);
    }

    static Nature starCreature(Ability... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.BEAR)),
                new Stats.Creature(new PrintedNumber.Star(), new PrintedNumber.Star()),
                abilities);
    }

    static Nature basicLand(LandType type) {
        return land(Set.of(Supertype.BASIC), Set.of(type));
    }

    static Nature land(Set<Supertype> supertypes, Set<LandType> types, Ability... abilities) {
        return card(
                new PrintedCost.None(),
                new TypeLine(supertypes, Set.of(CardType.LAND), Set.copyOf(types)),
                new Stats.None(),
                abilities);
    }

    static Nature enchantment(Ability... abilities) {
        return card(
                GREEN_COST,
                new TypeLine(Set.of(), Set.of(CardType.ENCHANTMENT), Set.of()),
                new Stats.None(),
                abilities);
    }

    private static Nature card(PrintedCost cost, TypeLine types, Stats stats, Ability... abilities) {
        var face = new Face(new Named("Test Card"), cost, Set.of(), types, stats, List.of(abilities));
        return new Nature.Card(new CardId(0), new CardDefinition(new Layout.Normal(face)));
    }

    static Selection.OfObjects permanents(ObjectFilter... filters) {
        return new Selection.Every(new Objects(Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(filters))));
    }

    static ObjectFilter type(CardType type) {
        return new ObjectFilter.OfType(type);
    }

    static Ability always(Selection.OfObjects objects, Modification... modifications) {
        return new Ability.Static(new Condition.Always(), new Continuous.Modify(objects, List.of(modifications)));
    }
}
