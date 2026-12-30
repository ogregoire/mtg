package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The spell types. */
@Rule("205.3k")
public enum SpellType implements Subtype {
    /** Adventure. */
    ADVENTURE,
    /** Arcane. */
    ARCANE,
    /** Lesson. */
    LESSON,
    /** Omen. */
    OMEN,
    /** Trap. */
    TRAP;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.INSTANT, CardType.SORCERY);
    }
}
