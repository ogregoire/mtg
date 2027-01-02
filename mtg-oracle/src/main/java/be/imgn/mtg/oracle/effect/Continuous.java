package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
import java.util.Set;

/** A continuous effect, which a static ability or the resolution of a spell or ability generates. */
@Rule("611.1")
public sealed interface Continuous {
    /**
     * It changes characteristics or controllers.
     *
     * @param objects the affected objects
     * @param modifications the changes
     */
    @Rule("611.1")
    record Modify(Selection.OfObjects objects, List<Modification> modifications) implements Continuous {
        public Modify {
            requireNonNull(objects, "objects");
            modifications = List.copyOf(modifications);
        }
    }

    /**
     * It prevents damage that would be dealt, as in "prevent all combat damage that would be dealt this turn".
     *
     * @param damage the damage that it watches for
     * @param amount how much of that damage it prevents
     * @param uses how often
     * @param then what happens right after damage was prevented, as in "you gain life equal to the damage prevented
     *     this way"; nothing for most
     */
    @Rule({"615.1", "615.1a", "615.5"})
    record Prevent(EventPattern damage, Prevented amount, Uses uses, List<Effect> then) implements Continuous {
        public Prevent {
            requireNonNull(damage, "damage");
            requireNonNull(amount, "amount");
            requireNonNull(uses, "uses");
            then = List.copyOf(then);
        }

        /**
         * Creates an effect that only prevents.
         *
         * @param damage the damage that it watches for
         * @param amount how much of that damage it prevents
         * @param uses how often
         */
        public Prevent(EventPattern damage, Prevented amount, Uses uses) {
            this(damage, amount, uses, List.of());
        }
    }

    /**
     * It replaces events.
     *
     * @param event the events to replace
     * @param replacement what happens instead
     * @param uses how often
     */
    @Rule("614.1")
    record Replace(EventPattern event, Replacement replacement, Uses uses) implements Continuous {
        public Replace {
            requireNonNull(event, "event");
            requireNonNull(replacement, "replacement");
            requireNonNull(uses, "uses");
        }
    }

    /**
     * Creatures can't attack. The condition is checked as if the chosen creatures already attacked.
     *
     * @param affected the creatures that this is said of
     * @param when when they can't: always, or as in "unless defending player controls an Island"
     */
    @Rule("508.1c")
    record CantAttack(ObjectFilter affected, Condition when) implements Continuous {
        public CantAttack {
            requireNonNull(affected, "affected");
            requireNonNull(when, "when");
        }

        /**
         * Creates an effect that always applies.
         *
         * @param affected the creatures that this is said of
         */
        public CantAttack(ObjectFilter affected) {
            this(affected, new Condition.Always());
        }
    }

    /**
     * Creatures attack each combat if able.
     *
     * @param affected the creatures that this is said of
     */
    @Rule("508.1d")
    record MustAttack(ObjectFilter affected) implements Continuous {
        public MustAttack {
            requireNonNull(affected, "affected");
        }
    }

    /**
     * Creatures can't block. The condition is checked as if the chosen creatures already blocked.
     *
     * @param affected the creatures that this is said of
     * @param when when they can't: always, or as in "unless a creature with greater power also blocks"
     */
    @Rule("509.1b")
    record CantBlock(ObjectFilter affected, Condition when) implements Continuous {
        public CantBlock {
            requireNonNull(affected, "affected");
            requireNonNull(when, "when");
        }

        /**
         * Creates an effect that always applies.
         *
         * @param affected the creatures that this is said of
         */
        public CantBlock(ObjectFilter affected) {
            this(affected, new Condition.Always());
        }
    }

    /**
     * Creatures can't be blocked, by anything or by what the card names: "can't be blocked by Walls", "can't be blocked
     * except by three or more creatures".
     *
     * @param affected the creatures that this is said of
     * @param by what can't block them
     */
    @Rule({"509.1b", "702.111b"})
    record CantBeBlocked(ObjectFilter affected, Blockers by) implements Continuous {
        public CantBeBlocked {
            requireNonNull(affected, "affected");
            requireNonNull(by, "by");
        }

        /**
         * Creates an effect by which nothing can block the creatures.
         *
         * @param affected the creatures that this is said of
         */
        public CantBeBlocked(ObjectFilter affected) {
            this(affected, new Blockers.Anything());
        }
    }

    /**
     * Permanents cannot be the target of certain spells and abilities.
     *
     * @param objects the permanents
     * @param sources the spells, and the sources of abilities
     */
    @Rule("115.1")
    record CantBeTargeted(ObjectFilter objects, ObjectFilter sources) implements Continuous {
        public CantBeTargeted {
            requireNonNull(objects, "objects");
            requireNonNull(sources, "sources");
        }
    }

    /**
     * Permanents cannot be destroyed.
     *
     * @param objects the permanents
     */
    @Rule("702.12b")
    record CantBeDestroyed(ObjectFilter objects) implements Continuous {
        public CantBeDestroyed {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A player may play more lands on each of their turns.
     *
     * @param players the player
     * @param amount how many more
     */
    @Rule("305.2")
    record AdditionalLandPlays(Selection.OfPlayers players, Amount amount) implements Continuous {
        public AdditionalLandPlays {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Permanents don't untap, as in "creatures don't untap during their controllers' untap steps".
     *
     * @param affected the permanents that this is said of
     * @param when when they don't untap, in which "it" is the permanent: "during its controller's untap step"
     */
    @Rule("502.3")
    record DoesntUntap(ObjectFilter affected, Condition when) implements Continuous {
        public DoesntUntap {
            requireNonNull(affected, "affected");
            requireNonNull(when, "when");
        }
    }

    /**
     * Players have no maximum hand size.
     *
     * @param players the players
     */
    @Rule("402.2")
    record RemoveMaximumHandSize(Selection.OfPlayers players) implements Continuous {
        public RemoveMaximumHandSize {
            requireNonNull(players, "players");
        }
    }

    /**
     * Spells can't be countered.
     *
     * @param spells the spells
     */
    @Rule({"101.2", "701.6a"})
    record CantBeCountered(ObjectFilter spells) implements Continuous {
        public CantBeCountered {
            requireNonNull(spells, "spells");
        }
    }

    /**
     * Players have a keyword ability, as in "You have shroud".
     *
     * @param players the players
     * @param keyword the keyword
     */
    @Rule({"113.1", "702.18a"})
    record PlayersHave(Selection.OfPlayers players, KeywordAbility.Simple keyword) implements Continuous {
        public PlayersHave {
            requireNonNull(players, "players");
            requireNonNull(keyword, "keyword");
        }
    }

    /**
     * Creatures block certain creatures if able.
     *
     * @param blockers the creatures that must block
     * @param attackers the creatures that they must block
     */
    @Rule("509.1c")
    record MustBlock(ObjectFilter blockers, ObjectFilter attackers) implements Continuous {
        public MustBlock {
            requireNonNull(blockers, "blockers");
            requireNonNull(attackers, "attackers");
        }
    }

    /**
     * Creatures can block more creatures than one.
     *
     * @param blockers the creatures
     * @param additional how many more
     */
    @Rule("509.1a")
    record AdditionalBlocks(ObjectFilter blockers, Quantity additional) implements Continuous {
        public AdditionalBlocks {
            requireNonNull(blockers, "blockers");
            requireNonNull(additional, "additional");
        }
    }

    /**
     * Creatures can attack as though they didn't have defender.
     *
     * @param affected the creatures that this is said of
     */
    @Rule({"609.4", "702.3b"})
    record AttackDespiteDefender(ObjectFilter affected) implements Continuous {
        public AttackDespiteDefender {
            requireNonNull(affected, "affected");
        }
    }

    /**
     * The controllers of creatures may have them assign their combat damage as though they weren't blocked.
     *
     * @param affected the creatures that this is said of
     */
    @Rule({"510.1b", "609.4"})
    record MayAssignAsUnblocked(ObjectFilter affected) implements Continuous {
        public MayAssignAsUnblocked {
            requireNonNull(affected, "affected");
        }
    }

    /**
     * Spells cost more mana to cast.
     *
     * @param spells the spells; {@link Selection.Each} when the condition is about each of them
     * @param mana how much more, as the card prints it, such as {3}, or as much for each of something
     * @param when when they do, as in "except during its controller's turn"
     */
    @Rule("601.2f")
    record CostMore(Selection.OfObjects spells, CostChange mana, Condition when) implements Continuous {
        public CostMore {
            requireNonNull(spells, "spells");
            requireNonNull(mana, "mana");
            requireNonNull(when, "when");
        }

        /**
         * Creates an effect that always applies.
         *
         * @param spells the spells
         * @param mana how much more
         */
        public CostMore(Selection.OfObjects spells, CostChange mana) {
            this(spells, mana, new Condition.Always());
        }
    }

    /**
     * Spells cost less mana to cast.
     *
     * @param spells the spells; {@link Selection.Each} when the condition is about each of them
     * @param mana how much less, as the card prints it, such as {3}, or as much for each of something
     * @param when when they do, as in "except during its controller's turn"
     */
    @Rule({"118.7a", "601.2f"})
    record CostLess(Selection.OfObjects spells, CostChange mana, Condition when) implements Continuous {
        public CostLess {
            requireNonNull(spells, "spells");
            requireNonNull(mana, "mana");
            requireNonNull(when, "when");
        }

        /**
         * Creates an effect that always applies.
         *
         * @param spells the spells
         * @param mana how much less
         */
        public CostLess(Selection.OfObjects spells, CostChange mana) {
            this(spells, mana, new Condition.Always());
        }
    }

    /**
     * Cards stay revealed for as long as the effect lasts, as in "your opponents play with their hands revealed".
     *
     * @param cards the cards
     */
    @Rule({"400.2", "701.20a"})
    record PlayWithRevealed(Selection.OfObjects cards) implements Continuous {
        public PlayWithRevealed {
            requireNonNull(cards, "cards");
        }
    }

    /**
     * Players can't cast certain spells.
     *
     * @param players the players
     * @param spells the spells that they can't cast
     */
    @Rule({"101.2", "601.3"})
    record CantCast(Selection.OfPlayers players, Spells spells) implements Continuous {
        public CantCast {
            requireNonNull(players, "players");
            requireNonNull(spells, "spells");
        }
    }

    /**
     * Players can't lose the game.
     *
     * @param players the players
     */
    @Rule({"101.2", "104.3b"})
    record CantLose(Selection.OfPlayers players) implements Continuous {
        public CantLose {
            requireNonNull(players, "players");
        }
    }

    /**
     * Players can't win the game.
     *
     * @param players the players
     */
    @Rule({"101.2", "104.2b"})
    record CantWin(Selection.OfPlayers players) implements Continuous {
        public CantWin {
            requireNonNull(players, "players");
        }
    }

    /**
     * Activated abilities can't be activated.
     *
     * @param sources the objects whose abilities these are
     * @param abilities which of their activated abilities
     */
    @Rule("602.5")
    record CantBeActivated(ObjectFilter sources, ActivatedAbilities abilities) implements Continuous {
        public CantBeActivated {
            requireNonNull(sources, "sources");
            requireNonNull(abilities, "abilities");
        }
    }

    /**
     * Only mana of some types can be spent on something, as in "Spend only black mana on X".
     *
     * @param mana the types of mana
     * @param on what the mana is spent on
     */
    @Rule({"107.3a", "601.2h"})
    record SpendOnly(Set<ManaType> mana, ManaUse on) implements Continuous {
        public SpendOnly {
            mana = setCopy(mana);
            requireNonNull(on, "on");
        }
    }

    /**
     * Players may spend mana of some types as though it were mana of any color, as in "You may spend blue mana as
     * though it were mana of any color to pay the activation costs of this creature's abilities". The cost and the mana
     * that is spent stay what they are.
     *
     * @param players who may spend mana that way
     * @param mana the types of mana that can be spent that way
     * @param on what that mana is then spent on
     */
    @Rule({"609.4", "609.4b"})
    record SpendAsAnyColor(Selection.OfPlayers players, Set<ManaType> mana, ManaUse on) implements Continuous {
        public SpendAsAnyColor {
            requireNonNull(players, "players");
            mana = setCopy(mana);
            requireNonNull(on, "on");
        }
    }

    /**
     * The equip costs that players pay cost less mana: "Equip costs you pay cost {1} less".
     *
     * @param players who pays less
     * @param mana how much less, as the card prints it
     */
    @Rule({"118.7a", "602.2b", "702.6a"})
    record EquipCostLess(Selection.OfPlayers players, ManaCost mana) implements Continuous {
        public EquipCostLess {
            requireNonNull(players, "players");
            requireNonNull(mana, "mana");
        }
    }

    /**
     * Players may look at cards that they could not see otherwise, for as long as the effect lasts, as in "You may look
     * at cards exiled with this creature". Where each player has cards of their own, as in "each player may look at
     * cards they exiled", {@link Selection.CurrentPlayer} is that player.
     *
     * @param players the players
     * @param cards the cards
     */
    @Rule({"406.3", "701.20e"})
    record MayLookAt(Selection.OfPlayers players, Selection.OfObjects cards) implements Continuous {
        public MayLookAt {
            requireNonNull(players, "players");
            requireNonNull(cards, "cards");
        }
    }

    /**
     * Players may play cards from where they are, as in "may play lands and cast spells from among those cards": to
     * play a card is to play it as a land or to cast it as a spell. The rules about when, and about how many lands,
     * apply as they do to the cards in a hand, and the costs are paid. Where each player has cards of their own,
     * {@link Selection.CurrentPlayer} is that player.
     *
     * @param players the players
     * @param cards the cards
     */
    @Rule({"305.1", "601.3", "701.18b"})
    record MayPlay(Selection.OfPlayers players, Selection.OfObjects cards) implements Continuous {
        public MayPlay {
            requireNonNull(players, "players");
            requireNonNull(cards, "cards");
        }
    }
}
