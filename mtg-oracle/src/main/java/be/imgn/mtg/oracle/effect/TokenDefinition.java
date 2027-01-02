package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.TypeLine;
import java.util.List;
import java.util.Set;

/**
 * The characteristics of a token.
 *
 * @param name the name
 * @param colors the colors
 * @param types the types
 * @param stats its power and toughness, if any
 * @param abilities its abilities
 */
@Rule("111.3")
public record TokenDefinition(
        TokenName name, Set<Color> colors, TypeLine types, Stats stats, List<WrittenAbility> abilities)
        implements CreatedToken {
    public TokenDefinition {
        requireNonNull(name, "name");
        colors = setCopy(colors);
        requireNonNull(types, "types");
        requireNonNull(stats, "stats");
        abilities = List.copyOf(abilities);
    }
}
