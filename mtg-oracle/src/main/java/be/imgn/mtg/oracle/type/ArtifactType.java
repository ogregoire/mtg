package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The artifact types. */
@Rule("205.3g")
public enum ArtifactType implements Subtype {
    /** Attraction. */
    ATTRACTION,
    /** Blood. */
    BLOOD,
    /** Bobblehead. */
    BOBBLEHEAD,
    /** Book. */
    BOOK,
    /** Clue. */
    CLUE,
    /** Communicator. */
    COMMUNICATOR,
    /** Contraption. */
    CONTRAPTION,
    /** Equipment. */
    EQUIPMENT,
    /** Food. */
    FOOD,
    /** Fortification. */
    FORTIFICATION,
    /** Gold. */
    GOLD,
    /** Heartwood. */
    HEARTWOOD,
    /** Incubator. */
    INCUBATOR,
    /** Infinity. */
    INFINITY,
    /** Junk. */
    JUNK,
    /** Lander. */
    LANDER,
    /** Map. */
    MAP,
    /** Mutagen. */
    MUTAGEN,
    /** Powerstone. */
    POWERSTONE,
    /** Spacecraft. */
    SPACECRAFT,
    /** Stone. */
    STONE,
    /** Treasure. */
    TREASURE,
    /** Vehicle. */
    VEHICLE,
    /** Vibranium. */
    VIBRANIUM;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.ARTIFACT);
    }
}
