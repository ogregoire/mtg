package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** A subtype. Each kind of subtype belongs to certain card types. */
@Rule("205.3")
public sealed interface Subtype extends SubtypeChoice
        permits ArtifactType,
                BattleType,
                CreatureType,
                DungeonType,
                EnchantmentType,
                LandType,
                PlanarType,
                PlaneswalkerType,
                SpellType {
    /**
     * Returns the card types that this subtype belongs to.
     *
     * @return the card types, of which an object needs at least one to have this subtype
     */
    @Rule("205.3d")
    Set<CardType> cardTypes();
}
