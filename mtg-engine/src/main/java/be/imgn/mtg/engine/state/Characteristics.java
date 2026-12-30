package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.TypeLine;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The characteristics of an object at one moment.
 *
 * @param names its names: usually one, but an object can have several or none
 * @param cost its mana cost
 * @param colors its colors
 * @param types its supertypes, card types and subtypes
 * @param abilities its abilities, in the order in which it got them
 * @param power its power, if it has one
 * @param toughness its toughness, if it has one
 */
@Rule("109.3")
public record Characteristics(
        Set<Named> names,
        PrintedCost cost,
        Set<Color> colors,
        TypeLine types,
        List<HeldAbility> abilities,
        OptionalInt power,
        OptionalInt toughness) {
    public Characteristics {
        names = setCopy(names);
        requireNonNull(cost, "cost");
        colors = setCopy(colors);
        requireNonNull(types, "types");
        abilities = List.copyOf(abilities);
        requireNonNull(power, "power");
        requireNonNull(toughness, "toughness");
    }

    /**
     * Returns whether the object has a card type.
     *
     * @param type the card type
     * @return whether it has that type
     */
    public boolean is(CardType type) {
        return types.cardTypes().contains(type);
    }

    /**
     * Returns whether the object has an ability.
     *
     * @param ability the ability
     * @return whether it has at least one instance of it
     */
    public boolean has(Ability ability) {
        return abilities.stream().anyMatch(held -> held.ability().equals(ability));
    }

    /**
     * Returns these characteristics with other colors.
     *
     * @param newColors the colors
     * @return the changed characteristics
     */
    public Characteristics withColors(Set<Color> newColors) {
        return new Characteristics(names, cost, newColors, types, abilities, power, toughness);
    }

    /**
     * Returns these characteristics with other types.
     *
     * @param newTypes the types
     * @return the changed characteristics
     */
    public Characteristics withTypes(TypeLine newTypes) {
        return new Characteristics(names, cost, colors, newTypes, abilities, power, toughness);
    }

    /**
     * Returns these characteristics with other abilities.
     *
     * @param newAbilities the abilities
     * @return the changed characteristics
     */
    public Characteristics withAbilities(List<HeldAbility> newAbilities) {
        return new Characteristics(names, cost, colors, types, newAbilities, power, toughness);
    }

    /**
     * Returns these characteristics with another power and toughness.
     *
     * @param newPower the power, if any
     * @param newToughness the toughness, if any
     * @return the changed characteristics
     */
    public Characteristics withPowerToughness(OptionalInt newPower, OptionalInt newToughness) {
        return new Characteristics(names, cost, colors, types, abilities, newPower, newToughness);
    }
}
