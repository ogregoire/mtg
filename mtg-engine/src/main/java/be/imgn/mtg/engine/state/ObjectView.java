package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import java.util.Optional;

/**
 * An object as the game sees it at one moment, with all continuous effects applied. It also serves as the last known
 * information about an object, and as the record of an object in an event of the past.
 *
 * @param object the object itself
 * @param copiable its copiable values: what a copy of it would get
 * @param characteristics its current characteristics
 * @param controller its current controller
 */
@Rule({"613.1", "613.2c", "113.7a"})
public record ObjectView(
        GameObject object, Characteristics copiable, Characteristics characteristics, PlayerId controller) {
    public ObjectView {
        requireNonNull(object, "object");
        requireNonNull(copiable, "copiable");
        requireNonNull(characteristics, "characteristics");
        requireNonNull(controller, "controller");
    }

    /**
     * Returns the identifier of the object.
     *
     * @return the identifier
     */
    public ObjectId id() {
        return object.id();
    }

    /**
     * Returns this view with other characteristics.
     *
     * @param newCharacteristics the characteristics
     * @return the changed view
     */
    public ObjectView with(Characteristics newCharacteristics) {
        return new ObjectView(object, copiable, newCharacteristics, controller);
    }

    /**
     * Returns this view with other copiable values, and no effects on them yet.
     *
     * @param values the copiable values
     * @return the changed view
     */
    @Rule("707.2")
    public ObjectView copying(Characteristics values) {
        return new ObjectView(object, values, values, controller);
    }

    /**
     * Returns this view with another controller.
     *
     * @param newController the controller
     * @return the changed view
     */
    public ObjectView controlledBy(PlayerId newController) {
        return new ObjectView(object, copiable, characteristics, newController);
    }

    /**
     * Returns this object as if it were attacking or blocking.
     *
     * @param role what it does in combat
     * @return the changed object
     */
    @Rule({"508.1c", "509.1b"})
    public ObjectView inCombat(CombatRole role) {
        var changed = object.withStatus(object.status().withCombat(Optional.of(role)));
        return new ObjectView(changed, copiable, characteristics, controller);
    }
}
