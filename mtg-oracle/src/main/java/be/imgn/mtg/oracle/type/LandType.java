package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The land types. */
@Rule("205.3i")
public enum LandType implements Subtype {
    /** Cave. */
    CAVE,
    /** Desert. */
    DESERT,
    /** Forest. */
    FOREST,
    /** Gate. */
    GATE,
    /** Island. */
    ISLAND,
    /** Lair. */
    LAIR,
    /** Locus. */
    LOCUS,
    /** Mine. */
    MINE,
    /** Mountain. */
    MOUNTAIN,
    /** Plains. */
    PLAINS,
    /** Planet. */
    PLANET,
    /** Power-Plant. */
    POWER_PLANT,
    /** Sphere. */
    SPHERE,
    /** Swamp. */
    SWAMP,
    /** Tower. */
    TOWER,
    /** Town. */
    TOWN,
    /** Urza's. */
    URZAS;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.LAND);
    }
}
