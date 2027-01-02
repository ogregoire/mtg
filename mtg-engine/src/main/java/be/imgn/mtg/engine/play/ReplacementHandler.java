package be.imgn.mtg.engine.play;

import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.oracle.effect.Replacement;
import java.util.List;
import java.util.function.BiFunction;

/** Applies one type of replacement or prevention effect to something that is about to happen. */
@FunctionalInterface
public interface ReplacementHandler {
    /**
     * Applies the effect.
     *
     * @param replacement the effect
     * @param proposal what it applies to
     * @return what happens instead
     */
    Result replace(Replacement replacement, Proposal proposal);

    /**
     * Creates an implementation for one type of effect.
     *
     * @param <R> the type of effect
     * @param type the type of effect
     * @param typed the implementation
     * @return the implementation, for any effect of that type
     */
    static <R extends Replacement> ReplacementHandler of(Class<R> type, Typed<R> typed) {
        return (replacement, proposal) -> typed.replace(type.cast(replacement), proposal);
    }

    /**
     * An implementation for one type of effect.
     *
     * @param <R> the type of effect
     */
    @FunctionalInterface
    interface Typed<R> {
        /**
         * Applies the effect.
         *
         * @param replacement the effect
         * @param proposal what it applies to
         * @return what happens instead
         */
        Result replace(R replacement, Proposal proposal);
    }

    /** What an effect applies to. */
    final class Proposal {
        private final Action action;
        private final Context context;
        private final int remaining;
        private final Asker asker;
        private final BiFunction<Replacement, Proposal, Result> other;

        Proposal(
                Action action,
                Context context,
                int remaining,
                Asker asker,
                BiFunction<Replacement, Proposal, Result> other) {
            this.action = action;
            this.context = context;
            this.remaining = remaining;
            this.asker = asker;
            this.other = other;
        }

        /** Applies an effect that this one contains to the same thing. */
        Result replace(Replacement contained) {
            return other.apply(contained, this);
        }

        Action action() {
            return action;
        }

        Context context() {
            return context;
        }

        int remaining() {
            return remaining;
        }

        Asker asker() {
            return asker;
        }
    }

    /** What happens instead, and how much of the effect it used. */
    final class Result {
        private final List<Action> actions;
        private final int used;

        private Result(List<Action> actions, int used) {
            this.actions = List.copyOf(actions);
            this.used = used;
        }

        static Result nothing(int used) {
            return new Result(List.of(), used);
        }

        static Result of(Action action, int used) {
            return new Result(List.of(action), used);
        }

        List<Action> actions() {
            return actions;
        }

        int used() {
            return used;
        }
    }
}
