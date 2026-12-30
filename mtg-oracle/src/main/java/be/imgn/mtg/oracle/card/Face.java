package be.imgn.mtg.oracle.card;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.TypeLine;
import java.util.List;
import java.util.Set;

/**
 * One set of characteristics printed on a card.
 *
 * @param name the name
 * @param cost the mana cost
 * @param colorIndicator the colors of the color indicator, or nothing without one
 * @param types the type line
 * @param stats the numbers in the lower right corner
 * @param abilities the abilities, in printed order
 */
@Rule("200.1")
public record Face(
        Named name,
        PrintedCost cost,
        Set<Color> colorIndicator,
        TypeLine types,
        Stats stats,
        List<WrittenAbility> abilities) {
    public Face {
        requireNonNull(name, "name");
        requireNonNull(cost, "cost");
        colorIndicator = setCopy(colorIndicator);
        requireNonNull(types, "types");
        requireNonNull(stats, "stats");
        abilities = List.copyOf(abilities);
    }
}
