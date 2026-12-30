package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;

/** What a spell or ability does as it resolves. */
@Rule("608.2c")
public sealed interface Instructions {
    /**
     * Creates instructions without targets.
     *
     * @param effects what happens, in order
     * @return the instructions
     */
    static Instructions of(Effect... effects) {
        return new Plain(List.of(), List.of(effects));
    }

    /**
     * Instructions to follow in order.
     *
     * @param targets the targets to choose
     * @param effects what happens, in order
     */
    @Rule("608.2c")
    record Plain(List<TargetSpec> targets, List<Effect> effects) implements Instructions {
        public Plain {
            targets = List.copyOf(targets);
            effects = List.copyOf(effects);
        }
    }

    /**
     * A choice between several instructions.
     *
     * @param quantity how many modes to choose
     * @param modes the modes, in printed order
     */
    @Rule("700.2")
    record Modal(Quantity quantity, List<Plain> modes) implements Instructions {
        public Modal {
            requireNonNull(quantity, "quantity");
            modes = List.copyOf(modes);
        }
    }
}
