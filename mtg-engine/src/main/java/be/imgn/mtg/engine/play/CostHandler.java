package be.imgn.mtg.engine.play;

import be.imgn.mtg.oracle.ability.CostComponent;

/** Pays one type of cost component. */
@FunctionalInterface
public interface CostHandler {
    /**
     * Pays a part of a cost.
     *
     * @param component the part
     * @param payment who pays, and for what
     * @throws IllegalActionException if the player cannot pay it
     */
    void pay(CostComponent component, Payment payment);

    /**
     * Creates an implementation for one type of component.
     *
     * @param <C> the type of component
     * @param type the type of component
     * @param typed the implementation
     * @return the implementation, for any component of that type
     */
    static <C extends CostComponent> CostHandler of(Class<C> type, Typed<C> typed) {
        return (component, payment) -> typed.pay(type.cast(component), payment);
    }

    /**
     * An implementation for one type of component.
     *
     * @param <C> the type of component
     */
    @FunctionalInterface
    interface Typed<C> {
        /**
         * Pays a part of a cost.
         *
         * @param component the part
         * @param payment who pays, and for what
         * @throws IllegalActionException if the player cannot pay it
         */
        void pay(C component, Payment payment);
    }
}
