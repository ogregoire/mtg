package be.imgn.mtg.oracle.select;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.SubtypeChoice;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;

/** A description of objects. */
@Rule("109.2")
public sealed interface ObjectFilter
        permits ObjectFilter.Any,
                ObjectFilter.OfType,
                ObjectFilter.OfSupertype,
                ObjectFilter.OfSubtype,
                ObjectFilter.OfColor,
                ObjectFilter.WithKeyword,
                ObjectFilter.WithName,
                ObjectFilter.WithStat,
                ObjectFilter.ControlledBy,
                ObjectFilter.OwnedBy,
                ObjectFilter.Among,
                ObjectFilter.State,
                ObjectFilter.Not,
                ObjectFilter.AllOf,
                ObjectFilter.AnyOf,
                ObjectFilter.AttackingPlayers,
                ObjectFilter.Did,
                ObjectFilter.Other,
                ObjectFilter.SharesWith,
                ObjectFilter.WithSingleTarget,
                ObjectFilter.AttachedTo,
                ObjectFilter.WithCounter,
                ObjectFilter.DealtDamageBy,
                ObjectFilter.WithExtreme,
                ObjectFilter.FromSource,
                ObjectFilter.ExiledBy,
                Selection.Reference {
    /**
     * Matches only the object that has the ability.
     *
     * @return the filter
     */
    static ObjectFilter self() {
        return new Selection.This();
    }

    /**
     * Matches only the selected objects. A reference is such a description by itself.
     *
     * @param objects the objects
     * @return the filter
     */
    static ObjectFilter among(Selection.OfObjects objects) {
        return objects instanceof Selection.Reference reference ? reference : new Among(objects);
    }

    /** Every object. */
    @Rule("109.2")
    record Any() implements ObjectFilter {}

    /**
     * Objects with a card type.
     *
     * @param type the card type
     */
    @Rule("205.2")
    record OfType(CardType type) implements ObjectFilter {
        public OfType {
            requireNonNull(type, "type");
        }
    }

    /**
     * Objects with a supertype.
     *
     * @param supertype the supertype
     */
    @Rule("205.4")
    record OfSupertype(Supertype supertype) implements ObjectFilter {
        public OfSupertype {
            requireNonNull(supertype, "supertype");
        }
    }

    /**
     * Objects with a subtype.
     *
     * @param subtype the subtype
     */
    @Rule("205.3")
    record OfSubtype(SubtypeChoice subtype) implements ObjectFilter {
        public OfSubtype {
            requireNonNull(subtype, "subtype");
        }
    }

    /**
     * Objects with a color.
     *
     * @param color the color
     */
    @Rule("105.2")
    record OfColor(ColorChoice color) implements ObjectFilter {
        public OfColor {
            requireNonNull(color, "color");
        }
    }

    /**
     * Objects with a keyword ability.
     *
     * @param keyword the keyword
     */
    @Rule("702.1d")
    record WithKeyword(KeywordAbility.Simple keyword) implements ObjectFilter {
        public WithKeyword {
            requireNonNull(keyword, "keyword");
        }
    }

    /**
     * Objects with a name.
     *
     * @param name the name
     */
    @Rule("201.2")
    record WithName(NameChoice name) implements ObjectFilter {
        public WithName {
            requireNonNull(name, "name");
        }
    }

    /**
     * Objects with a numeric characteristic in a range.
     *
     * @param stat the characteristic
     * @param comparison how to compare it
     * @param amount the number
     */
    @Rule({"208.1", "202.3"})
    record WithStat(Stat stat, Comparison comparison, Amount amount) implements ObjectFilter {
        public WithStat {
            requireNonNull(stat, "stat");
            requireNonNull(comparison, "comparison");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Objects that a player controls.
     *
     * @param players the player
     */
    @Rule("109.4")
    record ControlledBy(Selection.OfPlayers players) implements ObjectFilter {
        public ControlledBy {
            requireNonNull(players, "players");
        }
    }

    /**
     * Objects that a player owns.
     *
     * @param players the player
     */
    @Rule("108.3")
    record OwnedBy(Selection.OfPlayers players) implements ObjectFilter {
        public OwnedBy {
            requireNonNull(players, "players");
        }
    }

    /**
     * The selected objects themselves, for a selection that is not a reference.
     *
     * @param objects the objects
     */
    record Among(Selection.OfObjects objects) implements ObjectFilter {
        public Among {
            requireNonNull(objects, "objects");
            checkArgument(!(objects instanceof Selection.Reference), "%s is a description by itself", objects);
        }
    }

    /** A state that an object is in. */
    @Rule("110.5")
    enum State implements ObjectFilter {
        /** Tapped permanents. */
        @Rule("110.5")
        TAPPED,
        /** Untapped permanents. */
        @Rule("110.5")
        UNTAPPED,
        /** Attacking creatures. */
        @Rule("508.1k")
        ATTACKING,
        /** Blocking creatures. */
        @Rule("509.1g")
        BLOCKING,
        /** Tokens. */
        @Rule("111.1")
        TOKEN,
        /** Spells. */
        @Rule("112.1")
        SPELL,
        /** An activated ability on the stack. */
        @Rule({"113.3b", "602.2a"})
        ACTIVATED_ABILITY,
        /** A triggered ability on the stack. */
        @Rule({"113.3c", "603.3"})
        TRIGGERED_ABILITY,
        /** Cards, as in "casts a card": not a token, and not a copy of a card or of a spell. */
        @Rule({"108.2", "108.2b", "707.10"})
        CARD
    }

    /**
     * Objects that do not match a filter.
     *
     * @param filter the filter
     */
    record Not(ObjectFilter filter) implements ObjectFilter {
        public Not {
            requireNonNull(filter, "filter");
        }
    }

    /**
     * Objects that match every filter.
     *
     * @param filters the filters
     */
    record AllOf(List<ObjectFilter> filters) implements ObjectFilter {
        public AllOf {
            filters = List.copyOf(filters);
        }
    }

    /**
     * Objects that match at least one filter.
     *
     * @param filters the filters
     */
    record AnyOf(List<ObjectFilter> filters) implements ObjectFilter {
        public AnyOf {
            filters = List.copyOf(filters);
        }
    }

    /**
     * Is attacking one of the players.
     *
     * @param players the players
     */
    @Rule("508.1b")
    record AttackingPlayers(Selection.OfPlayers players) implements ObjectFilter {
        public AttackingPlayers {
            requireNonNull(players, "players");
        }
    }

    /**
     * Took part in an event before, as in "that attacked this turn".
     *
     * @param event the event
     * @param period when
     */
    @Rule("608.2i")
    record Did(EventPattern event, Period period) implements ObjectFilter {
        public Did {
            requireNonNull(event, "event");
            requireNonNull(period, "period");
        }
    }

    /**
     * Is another object than some, as in "each other creature".
     *
     * @param than the objects that it is not
     */
    @Rule("109.2")
    record Other(Selection.OfObjects than) implements ObjectFilter {
        public Other {
            requireNonNull(than, "than");
        }
    }

    /**
     * Shares at least one value of a characteristic with another object.
     *
     * @param characteristic the characteristic
     * @param other the other object
     */
    @Rule("109.3")
    record SharesWith(Characteristic characteristic, Selection.OfObjects other) implements ObjectFilter {
        public SharesWith {
            requireNonNull(characteristic, "characteristic");
            requireNonNull(other, "other");
        }
    }

    /** Is a spell or ability with exactly one target. */
    @Rule({"115.1", "115.7"})
    record WithSingleTarget() implements ObjectFilter {}

    /**
     * Is attached to an object, as in "each Equipment attached to it".
     *
     * @param object the object that it is attached to
     */
    @Rule({"301.5a", "701.3a"})
    record AttachedTo(Selection.OfObjects object) implements ObjectFilter {
        public AttachedTo {
            requireNonNull(object, "object");
        }
    }

    /**
     * Has at least one counter of a kind on it, as in "with a fate counter on it".
     *
     * @param kind the kind of counter
     */
    @Rule("122.1")
    record WithCounter(CounterKind kind) implements ObjectFilter {
        public WithCounter {
            requireNonNull(kind, "kind");
        }
    }

    /**
     * Was dealt damage by a source before, as in "a creature dealt damage by equipped creature this turn". The source
     * is what the description means now, not what it meant when the damage was dealt.
     *
     * @param sources what dealt the damage
     * @param period when
     */
    @Rule({"120.1", "608.2i"})
    record DealtDamageBy(ObjectFilter sources, Period period) implements ObjectFilter {
        public DealtDamageBy {
            requireNonNull(sources, "sources");
            requireNonNull(period, "period");
        }
    }

    /**
     * One of the objects of a kind, in the same zone, that no other of them is below or above in a number, as in
     * "nonland permanent with the lowest mana value". Several objects can be tied.
     *
     * @param extreme which end
     * @param stat the number
     * @param among the kind of objects that are compared, of which this is one
     */
    @Rule({"109.2", "202.3"})
    record WithExtreme(Extreme extreme, Stat stat, ObjectFilter among) implements ObjectFilter {
        public WithExtreme {
            requireNonNull(extreme, "extreme");
            requireNonNull(stat, "stat");
            requireNonNull(among, "among");
        }
    }

    /**
     * An ability whose source is of a kind, as in "activated ability from an artifact source".
     *
     * @param source what the object that the ability comes from is like
     */
    @Rule({"113.7", "113.7a"})
    record FromSource(ObjectFilter source) implements ObjectFilter {
        public FromSource {
            requireNonNull(source, "source");
        }
    }

    /**
     * A card in exile that one of some players exiled, as in "cards they exiled with this enchantment".
     *
     * @param players the players
     */
    @Rule({"406.2", "607.2b"})
    record ExiledBy(Selection.OfPlayers players) implements ObjectFilter {
        public ExiledBy {
            requireNonNull(players, "players");
        }
    }
}
