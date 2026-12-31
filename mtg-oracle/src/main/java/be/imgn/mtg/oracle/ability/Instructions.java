package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
import java.util.stream.Stream;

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
     * @param subjects what the effects refer to by position: the targets to choose, and what later words refer back to
     * @param effects what happens, in order
     */
    @Rule({"115.1", "608.2c"})
    record Plain(List<Mention> subjects, List<Effect> effects) implements Instructions {
        public Plain {
            subjects = List.copyOf(subjects);
            effects = List.copyOf(effects);
        }

        /**
         * Returns the targets to choose, in order.
         *
         * @return the targets
         */
        @Rule("115.1")
        public List<Target> targets() {
            return subjects.stream()
                    .flatMap(subject -> subject instanceof Target target ? Stream.of(target) : Stream.empty())
                    .toList();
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
