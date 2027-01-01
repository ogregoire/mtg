package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;

/**
 * A cost that the text of a spell adds to what it costs to cast, as in "As an additional cost to cast this spell,
 * sacrifice an artifact". Its controller pays it at the same time as the mana cost.
 *
 * @param cost the additional cost
 */
@Rule({"118.8", "601.2f"})
public record AdditionalCost(Cost cost) implements WrittenAbility {
    public AdditionalCost {
        requireNonNull(cost, "cost");
    }
}
