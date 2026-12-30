package be.imgn.mtg.oracle.ability;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;

/**
 * A keyword that a card writes instead of the abilities that it stands for. It is not an {@link Ability} itself,
 * because it can stand for abilities of any category, and for several of them.
 */
@Rule("702.1")
public sealed interface KeywordAbility extends WrittenAbility {
    /** Keyword abilities without parameters. */
    @Rule("702.1")
    enum Simple implements KeywordAbility {
        /** Deathtouch. */
        @Rule("702.2")
        DEATHTOUCH,
        /** Defender. */
        @Rule("702.3")
        DEFENDER,
        /** Double strike. */
        @Rule("702.4")
        DOUBLE_STRIKE,
        /** First strike. */
        @Rule("702.7")
        FIRST_STRIKE,
        /** Flash. */
        @Rule("702.8")
        FLASH,
        /** Flying. */
        @Rule("702.9")
        FLYING,
        /** Haste. */
        @Rule("702.10")
        HASTE,
        /** Hexproof. */
        @Rule("702.11")
        HEXPROOF,
        /** Indestructible. */
        @Rule("702.12")
        INDESTRUCTIBLE,
        /** Lifelink. */
        @Rule("702.15")
        LIFELINK,
        /** Reach. */
        @Rule("702.17")
        REACH,
        /** Shroud. */
        @Rule("702.18")
        SHROUD,
        /** Trample. */
        @Rule("702.19")
        TRAMPLE,
        /** Vigilance. */
        @Rule("702.20")
        VIGILANCE,
        /** Fear. */
        @Rule("702.36")
        FEAR,
        /** Menace. */
        @Rule("702.111")
        MENACE
    }

    /**
     * What an Aura can enchant.
     *
     * @param target what it can be attached to
     */
    @Rule("702.5a")
    record Enchant(TargetKind target) implements KeywordAbility {
        public Enchant {
            requireNonNull(target, "target");
        }
    }

    /**
     * It cannot be blocked if the defending player controls a certain land.
     *
     * @param lands the lands
     */
    @Rule("702.14a")
    record Landwalk(ObjectFilter lands) implements KeywordAbility {
        public Landwalk {
            requireNonNull(lands, "lands");
        }
    }

    /**
     * Protection from everything with a quality.
     *
     * @param quality the quality
     */
    @Rule("702.16a")
    record Protection(ObjectFilter quality) implements KeywordAbility {
        public Protection {
            requireNonNull(quality, "quality");
        }
    }
}
