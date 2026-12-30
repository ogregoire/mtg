package be.imgn.mtg.engine.play;

import be.imgn.mtg.oracle.effect.Effect;

/** Performs one type of effect. */
@FunctionalInterface
public interface EffectHandler {
    /**
     * Performs an effect.
     *
     * @param effect the effect
     * @param resolution the spell or ability that it is a part of
     */
    void perform(Effect effect, Resolution resolution);

    /**
     * Creates an implementation for one type of effect.
     *
     * @param <E> the type of effect
     * @param type the type of effect
     * @param typed the implementation
     * @return the implementation, for any effect of that type
     */
    static <E extends Effect> EffectHandler of(Class<E> type, Typed<E> typed) {
        return (effect, resolution) -> typed.perform(type.cast(effect), resolution);
    }

    /**
     * An implementation for one type of effect.
     *
     * @param <E> the type of effect
     */
    @FunctionalInterface
    interface Typed<E> {
        /**
         * Performs an effect.
         *
         * @param effect the effect
         * @param resolution the spell or ability that it is a part of
         */
        void perform(E effect, Resolution resolution);
    }
}
