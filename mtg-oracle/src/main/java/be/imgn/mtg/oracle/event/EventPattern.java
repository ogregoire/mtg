package be.imgn.mtg.oracle.event;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Place;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;

/** A description of events, which triggered abilities, replacement effects and questions about the past use. */
@Rule({"603.2", "614.1"})
public sealed interface EventPattern {
    /**
     * Describes objects that die.
     *
     * @param objects which objects
     * @return the description
     */
    @Rule("700.4")
    static EventPattern dies(ObjectFilter objects) {
        return new Dies(objects);
    }

    /**
     * Describes objects that enter the battlefield.
     *
     * @param objects which objects
     * @return the description
     */
    @Rule("603.6a")
    static EventPattern enters(ObjectFilter objects) {
        return new Enters(objects);
    }

    /**
     * A permanent enters the battlefield, from anywhere: "whenever a creature enters".
     *
     * @param objects which permanents
     */
    @Rule("603.6a")
    record Enters(ObjectFilter objects) implements EventPattern {
        public Enters {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A creature dies: it is put into a graveyard from the battlefield.
     *
     * @param objects which creatures
     */
    @Rule("700.4")
    record Dies(ObjectFilter objects) implements EventPattern {
        public Dies {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * An object moves from one zone to another, when the card names the zones.
     *
     * @param objects which objects
     * @param from where they come from
     * @param to where they go
     */
    @Rule("603.6")
    record ZoneChange(ObjectFilter objects, Place from, Place to) implements EventPattern {
        public ZoneChange {
            requireNonNull(objects, "objects");
            requireNonNull(from, "from");
            requireNonNull(to, "to");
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
     * A source deals damage.
     *
     * @param sources the sources
     * @param recipients to what, where each recipient is an event of its own if the text names them
     * @param kind which damage
     */
    @Rule({"120.1", "120.9", "603.2c"})
    record DealsDamage(ObjectFilter sources, DamageRecipients recipients, DamageKind kind) implements EventPattern {
        public DealsDamage {
            requireNonNull(sources, "sources");
            requireNonNull(recipients, "recipients");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * A step begins, as in "at the beginning of your upkeep".
     *
     * @param step the step, which is not a main phase
     * @param player during whose turn
     */
    @Rule("603.2b")
    record StepBegins(TurnPart step, Selection.OfPlayers player) implements EventPattern {
        public StepBegins {
            requireNonNull(step, "step");
            requireNonNull(player, "player");
            checkArgument(
                    step != TurnPart.PRECOMBAT_MAIN && step != TurnPart.POSTCOMBAT_MAIN, "%s is not a step", step);
        }
    }

    /**
     * A phase begins, as in "at the beginning of combat on your turn" said of the combat phase.
     *
     * @param phase the phase
     * @param player during whose turn
     */
    @Rule("603.2b")
    record PhaseBegins(Phase phase, Selection.OfPlayers player) implements EventPattern {
        public PhaseBegins {
            requireNonNull(phase, "phase");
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
     * A permanent becomes untapped. One that was already untapped does not become untapped.
     *
     * @param objects which permanents
     */
    @Rule({"603.2e", "701.26b"})
    record BecomesUntapped(ObjectFilter objects) implements EventPattern {
        public BecomesUntapped {
            requireNonNull(objects, "objects");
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
     * A player discards a card.
     *
     * @param player who discards
     * @param cards which cards
     */
    @Rule("701.9a")
    record Discard(Selection.OfPlayers player, ObjectFilter cards) implements EventPattern {
        public Discard {
            requireNonNull(player, "player");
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
     * A permanent or a player is dealt damage, by one or more sources at once, as in "Whenever this creature is dealt
     * damage" and "Whenever you're dealt damage".
     *
     * @param recipients the permanents or the players
     */
    @Rule({"120.1", "603.2c"})
    record IsDealtDamage(DamageRecipients recipients) implements EventPattern {
        public IsDealtDamage {
            requireNonNull(recipients, "recipients");
        }
    }

    /**
     * A spell or ability causes an event, as in "a spell or ability an opponent controls causes you to discard".
     *
     * @param event the event
     * @param cause which spells and abilities
     */
    @Rule("603.2")
    record CausedBy(EventPattern event, ObjectFilter cause) implements EventPattern {
        public CausedBy {
            requireNonNull(event, "event");
            requireNonNull(cause, "cause");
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
     * @param below the number
     */
    @Rule({"120.3a", "120.4c"})
    record DamageLowersLife(Selection.OfPlayers players, Amount below) implements EventPattern {
        public DamageLowersLife {
            requireNonNull(players, "players");
            requireNonNull(below, "below");
        }
    }

    /**
     * A spell is countered.
     *
     * @param objects the spells
     */
    @Rule("701.6a")
    record Countered(ObjectFilter objects) implements EventPattern {
        public Countered {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A player flips a coin.
     *
     * @param player the player
     */
    @Rule("705.1")
    record CoinFlip(Selection.OfPlayers player) implements EventPattern {
        public CoinFlip {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player shuffles their library.
     *
     * @param player who shuffles
     */
    @Rule({"701.24a", "701.24e"})
    record Shuffle(Selection.OfPlayers player) implements EventPattern {
        public Shuffle {
            requireNonNull(player, "player");
        }
    }
}
