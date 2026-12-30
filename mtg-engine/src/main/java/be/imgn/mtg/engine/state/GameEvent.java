package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.TurnPart;
import java.util.Optional;

/** Something that happened in the game. It shows the objects as they were when it happened. */
@Rule("608.2i")
public sealed interface GameEvent {
    /**
     * Returns what the event happened to. For an object that changed zones, that is the object that it became.
     *
     * @return the object or player
     */
    @Rule({"603.2", "400.7e"})
    Subject subject();

    /**
     * An object moved to another zone, or a token was created.
     *
     * @param before the object as it last existed in the previous zone, or empty for a new token
     * @param after the object that it became, or empty if it left the game with its owner
     */
    @Rule({"400.7", "603.6", "603.6c"})
    record ZoneChange(Optional<ObjectView> before, Optional<ObjectView> after) implements GameEvent {
        public ZoneChange {
            requireNonNull(before, "before");
            requireNonNull(after, "after");
        }

        @Override
        public Subject subject() {
            return after.or(() -> before).orElseThrow().id();
        }
    }

    /**
     * A permanent was destroyed.
     *
     * @param permanent the permanent, just before that
     */
    @Rule("701.8a")
    record Destruction(ObjectView permanent) implements GameEvent {
        public Destruction {
            requireNonNull(permanent, "permanent");
        }

        @Override
        public Subject subject() {
            return permanent.id();
        }
    }

    /**
     * A permanent was dealt damage.
     *
     * @param source what dealt it
     * @param permanent the permanent
     * @param amount how much
     * @param combat whether it was combat damage
     */
    @Rule("120.1")
    record DamageToPermanent(ObjectView source, ObjectView permanent, int amount, boolean combat) implements GameEvent {
        public DamageToPermanent {
            requireNonNull(source, "source");
            requireNonNull(permanent, "permanent");
        }

        @Override
        public Subject subject() {
            return permanent.id();
        }
    }

    /**
     * A player was dealt damage.
     *
     * @param source what dealt it
     * @param player the player
     * @param amount how much
     * @param combat whether it was combat damage
     */
    @Rule("120.1")
    record DamageToPlayer(ObjectView source, PlayerId player, int amount, boolean combat) implements GameEvent {
        public DamageToPlayer {
            requireNonNull(source, "source");
            requireNonNull(player, "player");
        }

        @Override
        public Subject subject() {
            return player;
        }
    }

    /**
     * A step or phase began.
     *
     * @param part the step or phase
     * @param player whose turn it was
     */
    @Rule("500.6")
    record TurnPartBegan(TurnPart part, PlayerId player) implements GameEvent {
        public TurnPartBegan {
            requireNonNull(part, "part");
            requireNonNull(player, "player");
        }

        @Override
        public Subject subject() {
            return player;
        }
    }

    /**
     * A spell was cast.
     *
     * @param spell the spell, whose controller cast it
     */
    @Rule("601.2i")
    record SpellCast(ObjectView spell) implements GameEvent {
        public SpellCast {
            requireNonNull(spell, "spell");
        }

        @Override
        public Subject subject() {
            return spell.id();
        }
    }

    /**
     * A creature was declared as an attacker.
     *
     * @param attacker the creature
     * @param attacked what it attacked
     */
    @Rule("508.3a")
    record Attack(ObjectView attacker, Subject attacked) implements GameEvent {
        public Attack {
            requireNonNull(attacker, "attacker");
            requireNonNull(attacked, "attacked");
        }

        @Override
        public Subject subject() {
            return attacker.id();
        }
    }

    /**
     * A creature blocked an attacking creature.
     *
     * @param blocker the blocking creature
     * @param attacker the creature that it blocked
     */
    @Rule("509.1g")
    record Block(ObjectView blocker, ObjectView attacker) implements GameEvent {
        public Block {
            requireNonNull(blocker, "blocker");
            requireNonNull(attacker, "attacker");
        }

        @Override
        public Subject subject() {
            return blocker.id();
        }
    }

    /**
     * A creature was declared as a blocker, whatever it blocks.
     *
     * @param blocker the creature
     */
    @Rule("509.3a")
    record BecameBlocking(ObjectView blocker) implements GameEvent {
        public BecameBlocking {
            requireNonNull(blocker, "blocker");
        }

        @Override
        public Subject subject() {
            return blocker.id();
        }
    }

    /**
     * An attacking creature became blocked.
     *
     * @param attacker the creature
     */
    @Rule("509.1h")
    record BecameBlocked(ObjectView attacker) implements GameEvent {
        public BecameBlocked {
            requireNonNull(attacker, "attacker");
        }

        @Override
        public Subject subject() {
            return attacker.id();
        }
    }

    /**
     * A player gained life.
     *
     * @param player the player
     * @param amount how much
     */
    @Rule("119.9")
    record LifeGain(PlayerId player, int amount) implements GameEvent {
        public LifeGain {
            requireNonNull(player, "player");
        }

        @Override
        public Subject subject() {
            return player;
        }
    }

    /**
     * A player lost life.
     *
     * @param player the player
     * @param amount how much
     */
    @Rule("119.3")
    record LifeLoss(PlayerId player, int amount) implements GameEvent {
        public LifeLoss {
            requireNonNull(player, "player");
        }

        @Override
        public Subject subject() {
            return player;
        }
    }

    /**
     * A player drew a card.
     *
     * @param player the player
     */
    @Rule("121.1")
    record CardDraw(PlayerId player) implements GameEvent {
        public CardDraw {
            requireNonNull(player, "player");
        }

        @Override
        public Subject subject() {
            return player;
        }
    }

    /**
     * A permanent became tapped.
     *
     * @param permanent the permanent
     */
    @Rule("603.2e")
    record BecameTapped(ObjectView permanent) implements GameEvent {
        public BecameTapped {
            requireNonNull(permanent, "permanent");
        }

        @Override
        public Subject subject() {
            return permanent.id();
        }
    }

    /**
     * A card is discarded.
     *
     * @param card the card in the hand
     */
    @Rule("701.9a")
    record Discard(ObjectView card) implements GameEvent {
        public Discard {
            requireNonNull(card, "card");
        }

        @Override
        public Subject subject() {
            return card.id();
        }
    }

    /**
     * A card is shown to all players.
     *
     * @param card the card
     */
    @Rule("701.20a")
    record Reveal(ObjectView card) implements GameEvent {
        public Reveal {
            requireNonNull(card, "card");
        }

        @Override
        public Subject subject() {
            return card.id();
        }
    }

    /**
     * A player looks at a card.
     *
     * @param player the player
     * @param card the card
     */
    @Rule("701.20e")
    record Look(PlayerId player, ObjectView card) implements GameEvent {
        public Look {
            requireNonNull(player, "player");
            requireNonNull(card, "card");
        }

        @Override
        public Subject subject() {
            return card.id();
        }
    }

    /**
     * An object becomes the target of a spell or ability.
     *
     * @param object the object
     */
    @Rule("115.1")
    record BecameTarget(ObjectView object) implements GameEvent {
        public BecameTarget {
            requireNonNull(object, "object");
        }

        @Override
        public Subject subject() {
            return object.id();
        }
    }
}
