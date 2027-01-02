package be.imgn.mtg.oracle.select;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;

/** What an effect refers to. */
@Rule("608.2")
public sealed interface Selection extends Mention {
    /** A selection of objects. */
    sealed interface OfObjects extends Selection, Discarded, Sacrificable, ObjectSet {}

    /**
     * A reference to objects that are already known, such as "this creature", "enchanted creature" and "that card". It
     * is also a description, which only those objects match.
     */
    @Rule("109.1")
    sealed interface Reference extends OfObjects, ObjectFilter
            permits Subject,
                    FromEvent,
                    Each.It,
                    This,
                    Enchanted,
                    Equipped,
                    Found,
                    Revealed,
                    LastRevealed,
                    LookedAt,
                    ChosenCards,
                    Sacrificed,
                    ChosenSource,
                    Exiled,
                    ExiledWith,
                    MovedTo,
                    JustExiled,
                    Created {}

    /** A selection of players. */
    sealed interface OfPlayers extends Selection {}

    /**
     * One of the subjects of the instructions: a target, or what later words refer back to. A subject that is not a
     * target is the same objects or players from the first time that the instructions use it.
     *
     * @param index the position of the subject, from 0
     */
    @Rule({"115.1", "608.2c"})
    record Subject(int index) implements Reference, OfPlayers, DamageRecipients {}

    /**
     * Something in the event that triggered the ability, as in "that creature".
     *
     * @param role its part in the event
     */
    @Rule("608.2k")
    record FromEvent(EventRole role) implements Reference, OfPlayers {
        public FromEvent {
            requireNonNull(role, "role");
        }
    }

    /**
     * Each object of a group, one at a time, as in "Each creature gets +1/+1 for each other creature that shares a
     * creature type with it" and "Return all creatures to their owners' hands". What is said about the group is worked
     * out for one object after the other, and {@link It} is that one object.
     *
     * @param objects the group
     */
    @Rule({"109.2", "608.2f"})
    record Each(ObjectSet objects) implements OfObjects {
        public Each {
            requireNonNull(objects, "objects");
        }

        /** The one object that {@link Each} is at: "it", or "its" in "its owner". */
        @Rule("608.2f")
        public record It() implements Reference {}
    }

    /**
     * Objects that are named otherwise, only while they are in a zone, as in "this card from your graveyard", and "the
     * rest" of the revealed cards after the cards of a kind among them were put elsewhere.
     *
     * @param zone the zone
     * @param objects the objects
     */
    @Rule({"109.2a", "113.6m"})
    record In(Location zone, OfObjects objects) implements OfObjects {
        public In {
            requireNonNull(zone, "zone");
            requireNonNull(objects, "objects");
        }
    }

    /** The object that has the ability. */
    @Rule("201.5")
    record This() implements Reference {}

    /** What the Aura that has the ability is attached to, as in "enchanted creature". */
    @Rule("303.4b")
    record Enchanted() implements Reference {}

    /**
     * The creature that the permanent that has the ability is attached to, as in "equipped creature". A permanent that
     * is attached to nothing refers to nothing.
     */
    @Rule({"301.5a", "301.5f"})
    record Equipped() implements Reference {}

    /**
     * Every object of a kind.
     *
     * @param objects the objects
     */
    @Rule("109.2")
    record Every(Objects objects) implements OfObjects {
        public Every {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Objects that a player chooses, without targeting them, as the effect is applied or the cost is paid.
     *
     * @param chooser who chooses
     * @param quantity how many
     * @param objects among which objects
     */
    @Rule("608.2d")
    record Chosen(OfPlayers chooser, Quantity quantity, ObjectSet objects) implements OfObjects {
        public Chosen {
            requireNonNull(chooser, "chooser");
            requireNonNull(quantity, "quantity");
            requireNonNull(objects, "objects");
        }
    }

    /** The controller of the ability. */
    @Rule("109.5")
    record You() implements OfPlayers {}

    /**
     * Every player of a group.
     *
     * @param group the players
     */
    @Rule("102.1")
    record EachPlayer(PlayerGroup group) implements OfPlayers {
        public EachPlayer {
            requireNonNull(group, "group");
        }
    }

    /**
     * The controller of an object.
     *
     * @param objects the object
     */
    @Rule("108.4")
    record ControllerOf(OfObjects objects) implements OfPlayers {
        public ControllerOf {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * The owner of an object.
     *
     * @param objects the object
     */
    @Rule("108.3")
    record OwnerOf(OfObjects objects) implements OfPlayers {
        public OwnerOf {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * The opponents of players, as in "one of their opponents' libraries".
     *
     * @param players the players whose opponents they are
     */
    @Rule({"102.2", "102.3"})
    record OpponentsOf(OfPlayers players) implements OfPlayers {
        public OpponentsOf {
            requireNonNull(players, "players");
        }
    }

    /** The player whose turn it is. */
    @Rule("102.1")
    record ActivePlayer() implements OfPlayers {}

    /** The cards that this spell or ability found in its last search. */
    @Rule({"608.2c", "701.23a"})
    record Found() implements Reference {}

    /** The cards that this spell or ability last revealed. */
    @Rule({"608.2c", "701.20a"})
    record Revealed() implements Reference {}

    /** The cards that this spell or ability last let a player look at. */
    @Rule({"608.2c", "701.20e"})
    record LookedAt() implements Reference {}

    /** The cards that this spell or ability last let a player choose. */
    @Rule({"608.2c", "608.2d"})
    record ChosenCards() implements Reference {}

    /**
     * The cards on top of a library, or of the library of each player.
     *
     * @param amount how many cards of each
     * @param zone the library
     */
    @Rule("401.1")
    record Top(Amount amount, PlayerZone.Library zone) implements OfObjects {
        public Top {
            requireNonNull(amount, "amount");
            requireNonNull(zone, "zone");
        }
    }

    /**
     * The cards of a library from the top down to the first card of a kind, which is the last of them, as in "cards
     * from the top of your library until you reveal a land card". If the library has no such card, these are all its
     * cards.
     *
     * @param zone the library
     * @param card the kind of card that ends them
     */
    @Rule({"401.1", "608.2c"})
    record TopUntil(PlayerZone.Library zone, ObjectFilter card) implements OfObjects {
        public TopUntil {
            requireNonNull(zone, "zone");
            requireNonNull(card, "card");
        }
    }

    /**
     * The card that ended a revealing "until": the last card that was revealed, which is of the kind that was looked
     * for, as in "that card" and "the revealed land card". It is nothing when the library had no card of the kind.
     */
    @Rule({"608.2c", "701.20a"})
    record LastRevealed() implements Reference {}

    /**
     * What was sacrificed to pay for this spell or ability, or because its instructions said so: "the sacrificed
     * creature", and "that creature" after "sacrifice a creature".
     */
    @Rule("608.2k")
    record Sacrificed() implements Reference {}

    /** The source of damage that a player chose. */
    @Rule("609.7a")
    record ChosenSource() implements Reference {}

    /** The player that this creature is attacking. */
    @Rule("508.5")
    record DefendingPlayer() implements OfPlayers {}

    /**
     * The one player, of several, that the words are applied to, as in "each player chooses a card from their hand".
     */
    @Rule("608.2f")
    record CurrentPlayer() implements OfPlayers {}

    /**
     * The cards that are still in exile and that an ability linked to this one exiled, as in "the exiled cards". An
     * ability is linked to itself, so these are the cards that this spell or ability has exiled; they are also those
     * that another ability printed on the same object exiled.
     */
    @Rule({"400.7j", "607.1c", "607.2a", "608.2c"})
    record Exiled() implements Reference {}

    /**
     * The cards that are still in exile and that the abilities printed on an object exiled, as in "cards exiled with
     * this artifact".
     *
     * @param object the object whose abilities exiled them
     */
    @Rule({"607.2a", "607.2b"})
    record ExiledWith(OfObjects object) implements Reference {
        public ExiledWith {
            requireNonNull(object, "object");
        }
    }

    /** The copies that this spell or ability last made, as in "the copy". */
    @Rule({"608.2c", "707.12"})
    record TheCopy() implements OfObjects {}

    /**
     * The one card, among cards in exile, that was exiled last, as in "the last creature card exiled with it". It is
     * nothing when none of them is in exile.
     *
     * @param cards the cards in exile
     */
    @Rule({"406.1", "607.2a"})
    record LastExiled(Objects cards) implements OfObjects {
        public LastExiled {
            requireNonNull(cards, "cards");
        }
    }

    /**
     * The objects that this spell or ability has put into a zone and that are still there, as in "that many cards"
     * after cards were put into a library.
     *
     * @param zone the zone
     */
    @Rule("608.2c")
    record MovedTo(Zone zone) implements Reference {
        public MovedTo {
            requireNonNull(zone, "zone");
        }
    }

    /**
     * Several groups together, as in "you and target opponent" and "each creature and each player".
     *
     * @param selections the groups
     */
    @Rule("608.2")
    record Together(List<Selection> selections) implements OfObjects, OfPlayers {
        public Together {
            selections = List.copyOf(selections);
        }
    }

    /**
     * Any one of several players, as in "any other player may pay 2 life": the first of them, in turn order, who does
     * it.
     *
     * @param players the players
     */
    @Rule({"101.4", "118.12"})
    record AnyOf(OfPlayers players) implements OfPlayers {
        public AnyOf {
            requireNonNull(players, "players");
        }
    }

    /**
     * Every player but some.
     *
     * @param players the others
     */
    @Rule("102.1")
    record Except(OfPlayers players) implements OfPlayers {
        public Except {
            requireNonNull(players, "players");
        }
    }

    /**
     * The players whose coin came up with a side in the last flips.
     *
     * @param side the side
     */
    @Rule("705.2")
    record WhoFlipped(CoinSide side) implements OfPlayers {
        public WhoFlipped {
            requireNonNull(side, "side");
        }
    }

    /**
     * The cards that the last instruction that exiled cards put into exile, as in "the card" after "each player exiles
     * the top card of their library". When a process is repeated, they are those of the last time.
     */
    @Rule("608.2c")
    record JustExiled() implements Reference {}

    /**
     * The player whose life total is at an end of the range of all life totals, as in "the player with the lowest life
     * total".
     *
     * @param extreme which end
     * @param chooserIfTied who chooses one of them, if two or more players are tied for it
     */
    @Rule({"119.1", "608.2d"})
    record WithLifeTotal(Extreme extreme, OfPlayers chooserIfTied) implements OfPlayers {
        public WithLifeTotal {
            requireNonNull(extreme, "extreme");
            requireNonNull(chooserIfTied, "chooserIfTied");
        }
    }

    /**
     * The players who exiled cards while these instructions were followed: "the player who exiled the card with the
     * greatest mana value".
     *
     * @param cards the cards
     */
    @Rule("608.2c")
    record WhoExiled(OfObjects cards) implements OfPlayers {
        public WhoExiled {
            requireNonNull(cards, "cards");
        }
    }

    /**
     * The players who did something before, as in "each opponent who cast a spell this turn". The event names the
     * players.
     *
     * @param did what they did
     * @param period when
     */
    @Rule("608.2i")
    record Who(EventPattern did, Period period) implements OfPlayers {
        public Who {
            requireNonNull(did, "did");
            requireNonNull(period, "period");
        }
    }

    /** The tokens that this spell or ability has created, as in "Exile them at the beginning of the next end step". */
    @Rule({"111.1", "608.2c"})
    record Created() implements Reference {}

    /**
     * "The tied players": the players who exiled the cards that {@link Condition.Tied} last found tied. When a process
     * is repeated, they are those of the last tie, so only the players who are still tied go on.
     */
    @Rule("608.2c")
    record TiedPlayers() implements OfPlayers {}
}
