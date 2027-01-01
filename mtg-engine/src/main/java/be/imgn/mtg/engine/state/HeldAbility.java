package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.AdditionalCost;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import java.util.List;

/**
 * An ability that an object has.
 *
 * @param written the ability as it is written, which is what the object can lose and what effects ask for
 * @param since the timestamp of the effect that granted it, or 0 if it comes with the object
 */
@Rule("613.7a")
public record HeldAbility(WrittenAbility written, long since) {
    public HeldAbility {
        requireNonNull(written, "written");
    }

    /**
     * Returns the abilities that the game uses: what the keyword stands for, or the ability itself.
     *
     * @return the abilities
     */
    @Rule({"113.3", "118.8", "702.1"})
    public List<Ability> meaning() {
        return switch (written) {
            case Ability ability -> List.of(ability);
            case KeywordAbility keyword -> Keywords.meaning(keyword);
            // Casting asks for the additional costs of a spell, and adds them to what it costs.
            case AdditionalCost _ -> List.of();
        };
    }
}
