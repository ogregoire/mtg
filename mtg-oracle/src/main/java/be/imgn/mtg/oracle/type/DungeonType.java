package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The dungeon types. */
@Rule("205.3p")
public enum DungeonType implements Subtype {
    /** Undercity. */
    UNDERCITY;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.DUNGEON);
    }
}
