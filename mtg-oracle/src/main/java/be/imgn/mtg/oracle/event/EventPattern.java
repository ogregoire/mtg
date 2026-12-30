package be.imgn.mtg.oracle.event;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Condition;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** A description of events, which triggered abilities, replacement effects and questions about the past use. */
@Rule({"603.2", "614.1"})
public sealed interface EventPattern {
    /**
     * Describes objects that go to the graveyard from the battlefield.
     *
     * @param objects which objects
     * @return the description
     */
    @Rule("700.4")
    static EventPattern dies(ObjectFilter objects) {
        return new ZoneChange(objects, Set.of(Zone.BATTLEFIELD), Set.of(Zone.GRAVEYARD));
    }

    /**
     * Describes objects that enter the battlefield from anywhere.
     *
     * @param objects which objects
     * @return the description
     */
    @Rule("603.6a")
    static EventPattern enters(ObjectFilter objects) {
        return new ZoneChange(objects, EnumSet.complementOf(EnumSet.of(Zone.BATTLEFIELD)), Set.of(Zone.BATTLEFIELD));
    }

    /**
     * An object moves from one zone to another.
     *
     * @param objects which objects
     * @param from from which zones
     * @param to to which zones
     */
    @Rule("603.6")
    record ZoneChange(ObjectFilter objects, Set<Zone> from, Set<Zone> to) implements EventPattern {
        public ZoneChange {
            requireNonNull(objects, "objects");
            from = setCopy(from);
            to = setCopy(to);
        }
    }

    /**
     * A permanent is destroyed.
     *
     * @param objects which permanents
     */
    @Rule("701.8a")
    record Destruction(ObjectFilter objects) implements EventPattern {
        public Destruction {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A source deals damage to a permanent.
     *
     * @param sources by which sources
     * @param recipients to which permanents
     * @param kind the kind of damage
     */
    @Rule("120.1")
    record DamageToObject(ObjectFilter sources, ObjectFilter recipients, DamageKind kind) implements EventPattern {
        public DamageToObject {
            requireNonNull(sources, "sources");
            requireNonNull(recipients, "recipients");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * A player is dealt damage.
     *
     * @param sources by which sources
     * @param recipients to which players
     * @param kind the kind of damage
     */
    @Rule("120.1")
    record DamageToPlayer(ObjectFilter sources, Selection.OfPlayers recipients, DamageKind kind)
            implements EventPattern {
        public DamageToPlayer {
            requireNonNull(sources, "sources");
            requireNonNull(recipients, "recipients");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * A step or phase begins.
     *
     * @param part the step or phase
     * @param player during whose turn
     */
    @Rule("603.2b")
    record TurnPartBegins(TurnPart part, Selection.OfPlayers player) implements EventPattern {
        public TurnPartBegins {
            requireNonNull(part, "part");
            requireNonNull(player, "player");
        }
    }

    /**
     * A player casts a spell.
     *
     * @param spells which spells
     * @param player who casts them
     */
    @Rule("601.2i")
    record SpellCast(ObjectFilter spells, Selection.OfPlayers player) implements EventPattern {
        public SpellCast {
            requireNonNull(spells, "spells");
            requireNonNull(player, "player");
        }
    }

    /**
     * A creature attacks.
     *
     * @param attackers which creatures
     */
    @Rule("508.3a")
    record Attack(ObjectFilter attackers) implements EventPattern {
        public Attack {
            requireNonNull(attackers, "attackers");
        }
    }

    /**
     * A creature blocks a creature.
     *
     * @param blockers the blocking creatures
     * @param attackers the creatures they block
     */
    @Rule("509.3a")
    record Block(ObjectFilter blockers, ObjectFilter attackers) implements EventPattern {
        public Block {
            requireNonNull(blockers, "blockers");
            requireNonNull(attackers, "attackers");
        }
    }

    /**
     * An attacking creature becomes blocked.
     *
     * @param attackers which creatures
     */
    @Rule("509.3c")
    record BecomesBlocked(ObjectFilter attackers) implements EventPattern {
        public BecomesBlocked {
            requireNonNull(attackers, "attackers");
        }
    }

    /**
     * A player gains life.
     *
     * @param player the player
     */
    @Rule("119.9")
    record LifeGain(Selection.OfPlayers player) implements EventPattern {
        public LifeGain {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player loses life.
     *
     * @param player the player
     */
    @Rule("119.3")
    record LifeLoss(Selection.OfPlayers player) implements EventPattern {
        public LifeLoss {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player draws a card.
     *
     * @param player the player
     */
    @Rule("121.1")
    record CardDraw(Selection.OfPlayers player) implements EventPattern {
        public CardDraw {
            requireNonNull(player, "player");
        }
    }

    /**
     * A permanent becomes tapped.
     *
     * @param objects which permanents
     */
    @Rule("603.2e")
    record BecomesTapped(ObjectFilter objects) implements EventPattern {
        public BecomesTapped {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A card is discarded.
     *
     * @param cards which cards
     */
    @Rule("701.9a")
    record Discard(ObjectFilter cards) implements EventPattern {
        public Discard {
            requireNonNull(cards, "cards");
        }
    }

    /**
     * One of several things happens, as in "attacks or blocks".
     *
     * @param patterns the possibilities
     */
    @Rule("603.2")
    record AnyOf(List<EventPattern> patterns) implements EventPattern {
        public AnyOf {
            patterns = List.copyOf(patterns);
        }
    }

    /**
     * An object becomes the target of a spell or ability.
     *
     * @param objects which objects
     */
    @Rule("115.1")
    record BecomesTarget(ObjectFilter objects) implements EventPattern {
        public BecomesTarget {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Something is true, as in "when you control no other creatures".
     *
     * @param condition what is true
     */
    @Rule("603.8")
    record StateHolds(Condition condition) implements EventPattern {
        public StateHolds {
            requireNonNull(condition, "condition");
        }
    }

    /**
     * A creature blocks, whatever and however many creatures it blocks.
     *
     * @param blockers which creatures
     */
    @Rule("509.3a")
    record BecomesBlocking(ObjectFilter blockers) implements EventPattern {
        public BecomesBlocking {
            requireNonNull(blockers, "blockers");
        }
    }

    /**
     * A source deals damage, to one or more recipients at once.
     *
     * @param sources the sources
     * @param kind which damage
     */
    @Rule({"120.9", "603.2c"})
    record DealsDamage(ObjectFilter sources, DamageKind kind) implements EventPattern {
        public DealsDamage {
            requireNonNull(sources, "sources");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * A permanent is dealt damage, by one or more sources at once.
     *
     * @param recipients the permanents
     */
    @Rule({"120.1", "603.2c"})
    record IsDealtDamage(ObjectFilter recipients) implements EventPattern {
        public IsDealtDamage {
            requireNonNull(recipients, "recipients");
        }
    }

    /**
     * An event is caused by a spell or ability that one of the players controls.
     *
     * @param event the event
     * @param controllers the players
     */
    @Rule("603.2")
    record Caused(EventPattern event, Selection.OfPlayers controllers) implements EventPattern {
        public Caused {
            requireNonNull(event, "event");
            requireNonNull(controllers, "controllers");
        }
    }

    /**
     * A permanent is tapped for mana.
     *
     * @param permanents the permanents
     * @param players who taps it
     */
    @Rule({"106.12", "106.12a"})
    record TappedForMana(ObjectFilter permanents, Selection.OfPlayers players) implements EventPattern {
        public TappedForMana {
            requireNonNull(permanents, "permanents");
            requireNonNull(players, "players");
        }
    }

    /**
     * Damage makes a player lose so much life that less than a number remains.
     *
     * @param players the players
     * @param minimum the number
     */
    @Rule({"120.3a", "120.4c"})
    record DamageLowersLife(Selection.OfPlayers players, int minimum) implements EventPattern {
        public DamageLowersLife {
            requireNonNull(players, "players");
        }
    }
}
