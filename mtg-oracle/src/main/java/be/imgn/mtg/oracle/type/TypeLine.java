package be.imgn.mtg.oracle.type;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static be.imgn.gaia.core.collect.Sets.setCopy;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/**
 * The supertypes, card types and subtypes of an object.
 *
 * @param supertypes the supertypes
 * @param cardTypes the card types
 * @param subtypes the subtypes
 */
@Rule("205.1")
public record TypeLine(Set<Supertype> supertypes, Set<CardType> cardTypes, Set<Subtype> subtypes) {
    public TypeLine {
        supertypes = setCopy(supertypes);
        cardTypes = setCopy(cardTypes);
        subtypes = setCopy(subtypes);
        for (var subtype : subtypes) {
            checkArgument(
                    subtype.cardTypes().stream().anyMatch(cardTypes::contains),
                    "%s does not belong to any of %s",
                    subtype,
                    cardTypes);
        }
    }
}
