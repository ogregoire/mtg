package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The battle types. */
@Rule("205.3q")
public enum BattleType implements Subtype {
    /** Siege. */
    SIEGE;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.BATTLE);
    }
}
