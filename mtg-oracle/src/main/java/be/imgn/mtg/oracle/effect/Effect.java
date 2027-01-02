package be.imgn.mtg.oracle.effect;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.PhaseReference;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;

/** An instruction that is followed as a spell or ability resolves. */
@Rule("608.2c")
public sealed interface Effect {
    /**
     * An object deals damage.
     *
     * @param source what deals the damage
     * @param damage how much damage it deals, and to what
     */
    @Rule({"120.1", "120.2b"})
    record DealDamage(Selection.OfObjects source, Damage damage) implements Effect {
        public DealDamage {
            requireNonNull(source, "source");
            requireNonNull(damage, "damage");
        }

        /**
         * Deals the same damage to everything that is selected.
         *
         * @param source what deals the damage
         * @param amount how much
         * @param recipients the objects and players
         */
        public DealDamage(Selection.OfObjects source, Amount amount, Selection recipients) {
            this(source, new Damage.To(amount, recipients));
        }
    }

    /**
     * Permanents are destroyed.
     *
     * @param objects the permanents
     */
    @Rule("701.8a")
    record Destroy(Selection.OfObjects objects) implements Effect {
        public Destroy {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Permanents can't be regenerated while these instructions are followed, which also holds for a destruction before
     * this sentence.
     *
     * @param objects the permanents
     */
    @Rule({"608.2c", "614.17a", "701.19c"})
    record CantBeRegenerated(Selection.OfObjects objects) implements Effect {
        public CantBeRegenerated {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Objects are exiled: they are put into the exile zone, which all players share, from wherever they are. Unless the
     * card says otherwise, they are exiled face up.
     *
     * @param objects the objects, which say where they are
     * @param exiling what the card says about how they are exiled
     */
    @Rule({"406.1", "406.2", "406.3", "701.13a"})
    record Exile(Selection.OfObjects objects, List<Exiling> exiling) implements Effect {
        public Exile {
            requireNonNull(objects, "objects");
            exiling = List.copyOf(exiling);
        }

        /**
         * Creates the effect for objects that are exiled as the rules say.
         *
         * @param objects the objects, which say where they are
         */
        public Exile(Selection.OfObjects objects) {
            this(objects, List.of());
        }
    }

    /**
     * Objects are put into a zone, as in "return to its owner's hand" and "put on top of your library".
     *
     * @param objects the objects, which say where they are
     * @param destination where they go
     */
    @Rule({"400.3", "400.7"})
    record Move(Selection.OfObjects objects, Destination destination) implements Effect {
        public Move {
            requireNonNull(objects, "objects");
            requireNonNull(destination, "destination");
        }
    }

    /**
     * Players sacrifice permanents that they control.
     *
     * @param players the players
     * @param what which permanents, or how many of which kind each of them chooses
     */
    @Rule("701.21a")
    record Sacrifice(Selection.OfPlayers players, Sacrificable what) implements Effect {
        public Sacrifice {
            requireNonNull(players, "players");
            requireNonNull(what, "what");
        }
    }

    /**
     * Permanents are tapped.
     *
     * @param objects the permanents
     */
    @Rule("701.26a")
    record Tap(Selection.OfObjects objects) implements Effect {
        public Tap {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Permanents are untapped.
     *
     * @param objects the permanents
     */
    @Rule("701.26b")
    record Untap(Selection.OfObjects objects) implements Effect {
        public Untap {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Spells or abilities are countered.
     *
     * @param objects what is countered
     */
    @Rule("701.6a")
    record Counter(Selection.OfObjects objects) implements Effect {
        public Counter {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Counters are distributed among targets, as their controller announced with the targets: "distribute three +1/+1
     * counters among one, two, or three target creatures". Each target gets at least one.
     *
     * @param total how many counters in all
     * @param kind the kind of counter
     * @param among the targets
     */
    @Rule({"122.6", "601.2d"})
    record DistributeCounters(Amount total, CounterKind kind, Selection.Subject among) implements Effect {
        public DistributeCounters {
            requireNonNull(total, "total");
            requireNonNull(kind, "kind");
            requireNonNull(among, "among");
        }
    }

    /**
     * Counters are put on objects.
     *
     * @param objects the objects
     * @param amount how many on each
     * @param kind the kind of counter
     */
    @Rule("122.6")
    record PutCounters(Selection.OfObjects objects, Amount amount, CounterKind kind) implements Effect {
        public PutCounters {
            requireNonNull(objects, "objects");
            requireNonNull(amount, "amount");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * Counters are removed from objects. An object with fewer counters than the amount loses those that it has.
     *
     * @param objects the objects
     * @param amount how many from each
     * @param kind the kind of counter
     */
    @Rule("122.1")
    record RemoveCounters(Selection.OfObjects objects, Removed amount, CounterKind kind) implements Effect {
        public RemoveCounters {
            requireNonNull(objects, "objects");
            requireNonNull(amount, "amount");
            requireNonNull(kind, "kind");
        }
    }

    /**
     * Players draw cards.
     *
     * @param players the players
     * @param amount how many cards
     */
    @Rule("121.1")
    record Draw(Selection.OfPlayers players, Amount amount) implements Effect {
        public Draw {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Players discard cards.
     *
     * @param players the players
     * @param what which cards, or how many and who or what decides which
     */
    @Rule({"701.9a", "701.9b"})
    record Discard(Selection.OfPlayers players, Discarded what) implements Effect {
        public Discard {
            requireNonNull(players, "players");
            requireNonNull(what, "what");
        }
    }

    /**
     * Players gain life.
     *
     * @param players the players
     * @param amount how much
     */
    @Rule("119.3")
    record GainLife(Selection.OfPlayers players, Amount amount) implements Effect {
        public GainLife {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Players lose life.
     *
     * @param players the players
     * @param amount how much
     */
    @Rule("119.3")
    record LoseLife(Selection.OfPlayers players, Amount amount) implements Effect {
        public LoseLife {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * A player adds mana to their mana pool.
     *
     * @param player the player
     * @param mana which mana
     */
    @Rule("106.4")
    record AddMana(Selection.OfPlayers player, ProducedMana mana) implements Effect {
        public AddMana {
            requireNonNull(player, "player");
            requireNonNull(mana, "mana");
        }
    }

    /**
     * Players create tokens.
     *
     * @param players the players
     * @param amount how many tokens each
     * @param token the token
     */
    @Rule({"111.2", "701.7a"})
    record CreateTokens(Selection.OfPlayers players, Amount amount, CreatedToken token) implements Effect {
        public CreateTokens {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
            requireNonNull(token, "token");
        }
    }

    /**
     * The text gives X its value, as in "X is the mana value of that card" and "create an X/X … token, where X is the
     * number of cards in your hand": the controller does not choose it. It stands after the instruction that uses X, as
     * on the card, and it is read before the instructions that it belongs to are followed.
     *
     * @param amount the value of X
     */
    @Rule("107.3c")
    record XIs(Amount amount) implements Effect {
        public XIs {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * Objects are copied. The copy of a card is created in the zone that the card is in. {@link Selection.TheCopy} then
     * refers to the copies.
     *
     * @param objects what is copied
     */
    @Rule({"707.2", "707.12"})
    record Copy(Selection.OfObjects objects) implements Effect {
        public Copy {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A player casts spells while these instructions are followed, whatever the time and the types of the spells. A
     * spell that can't be cast stays where it is.
     *
     * @param player who casts
     * @param spells the cards or copies to cast
     * @param payment what the player pays for them
     */
    @Rule({"601.2", "608.2g"})
    record Cast(Selection.OfPlayers player, Selection.OfObjects spells, SpellPayment payment) implements Effect {
        public Cast {
            requireNonNull(player, "player");
            requireNonNull(spells, "spells");
            requireNonNull(payment, "payment");
        }
    }

    /**
     * A continuous effect begins.
     *
     * @param effect the effect
     * @param duration how long it lasts
     */
    @Rule("611.2")
    record Apply(Continuous effect, Duration duration) implements Effect {
        public Apply {
            requireNonNull(effect, "effect");
            requireNonNull(duration, "duration");
        }
    }

    /**
     * Permanents are regenerated: the next time each of them would be destroyed this turn, it is not.
     *
     * @param objects the permanents
     */
    @Rule({"701.19a", "701.19b"})
    record Regenerate(Selection.OfObjects objects) implements Effect {
        public Regenerate {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * A delayed triggered ability is created. It can refer to the targets of the spell or ability that creates it. The
     * targets of its own come after these.
     *
     * @param ability the ability
     * @param duration how long it can trigger; without a duration, it triggers only once
     */
    @Rule({"603.7a", "603.7b", "603.7c"})
    record Delay(Ability.Triggered ability, Duration duration) implements Effect {
        public Delay {
            requireNonNull(ability, "ability");
            requireNonNull(duration, "duration");
        }
    }

    /**
     * A player may do something. If several players may, each decides, and those who do it do it at the same time;
     * {@link Selection.CurrentPlayer} then refers to each of them.
     *
     * @param player the player
     * @param effects what the player may do
     */
    @Rule({"101.4", "608.2d"})
    record May(Selection.OfPlayers player, List<Effect> effects) implements Effect {
        public May {
            requireNonNull(player, "player");
            effects = List.copyOf(effects);
        }
    }

    /**
     * Something happens only if a condition is true.
     *
     * @param condition the condition
     * @param then what happens if it is true
     * @param otherwise what happens if it is not
     */
    @Rule("608.2c")
    record If(Condition condition, List<Effect> then, List<Effect> otherwise) implements Effect {
        public If {
            requireNonNull(condition, "condition");
            then = List.copyOf(then);
            otherwise = List.copyOf(otherwise);
        }
    }

    /**
     * Players put cards from the top of their library into their graveyard.
     *
     * @param players the players
     * @param amount how many cards
     */
    @Rule("701.17a")
    record Mill(Selection.OfPlayers players, Amount amount) implements Effect {
        public Mill {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * A player searches a library for cards. {@link Selection.Found} refers to what the player found.
     *
     * @param player who searches
     * @param zone the library, or the library of each of several players
     * @param quantity how many cards to find
     * @param cards which cards
     */
    @Rule({"701.23a", "701.23b", "701.23d"})
    record Search(Selection.OfPlayers player, PlayerZone.Library zone, Quantity quantity, ObjectFilter cards)
            implements Effect {
        public Search {
            requireNonNull(player, "player");
            requireNonNull(zone, "zone");
            requireNonNull(quantity, "quantity");
            requireNonNull(cards, "cards");
        }
    }

    /**
     * Players shuffle cards into a library. The library is shuffled even if no card is put into it.
     *
     * @param players the players who shuffle
     * @param cards the cards that they shuffle into it
     * @param library the library
     */
    @Rule({"701.24c", "701.24d"})
    record ShuffleInto(Selection.OfPlayers players, Selection.OfObjects cards, PlayerZone.Library library)
            implements Effect {
        public ShuffleInto {
            requireNonNull(players, "players");
            requireNonNull(cards, "cards");
            requireNonNull(library, "library");
        }
    }

    /**
     * Players shuffle their library.
     *
     * @param players the players
     */
    @Rule("701.24a")
    record Shuffle(Selection.OfPlayers players) implements Effect {
        public Shuffle {
            requireNonNull(players, "players");
        }
    }

    /**
     * A player shows cards to all players. {@link Selection.Revealed} then refers to them.
     *
     * @param player who reveals
     * @param cards the cards
     */
    @Rule("701.20a")
    record Reveal(Selection.OfPlayers player, Selection.OfObjects cards) implements Effect {
        public Reveal {
            requireNonNull(player, "player");
            requireNonNull(cards, "cards");
        }
    }

    /**
     * A player chooses what happens, while the effect is applied.
     *
     * @param player who chooses
     * @param options the possibilities, each with its effects
     */
    @Rule("608.2d")
    record ChooseOne(Selection.OfPlayers player, List<List<Effect>> options) implements Effect {
        public ChooseOne {
            requireNonNull(player, "player");
            options = options.stream().map(List::copyOf).toList();
        }
    }

    /** A player chooses a value, which later words refer to as the chosen one. */
    @Rule({"607.2d", "608.2d"})
    sealed interface ChooseValue extends Effect {
        /**
         * Returns who chooses.
         *
         * @return the player
         */
        Selection.OfPlayers player();
    }

    /**
     * A player chooses a color. {@link be.imgn.mtg.oracle.mana.ColorChoice.ChosenColor} refers to it.
     *
     * @param player who chooses
     */
    @Rule("105.4")
    record ChooseColor(Selection.OfPlayers player) implements ChooseValue {
        public ChooseColor {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player chooses a creature type. {@link be.imgn.mtg.oracle.type.SubtypeChoice.ChosenCreatureType} refers to it.
     *
     * @param player who chooses
     */
    @Rule("205.3m")
    record ChooseCreatureType(Selection.OfPlayers player) implements ChooseValue {
        public ChooseCreatureType {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player chooses a card name. {@link be.imgn.mtg.oracle.card.NameChoice.ChosenCardName} refers to it.
     *
     * @param player who chooses
     */
    @Rule("201.4")
    record ChooseCardName(Selection.OfPlayers player) implements ChooseValue {
        public ChooseCardName {
            requireNonNull(player, "player");
        }
    }

    /**
     * A player chooses a step or phase among those that the card names, as in "chooses draw step, main phase, or combat
     * phase". {@link be.imgn.mtg.oracle.event.TurnPeriodChoice.ChosenStepOrPhase} refers to it.
     *
     * @param player who chooses
     * @param options the steps and phases to choose from
     */
    @Rule("608.2d")
    record ChooseStepOrPhase(Selection.OfPlayers player, List<TurnPeriod> options) implements ChooseValue {
        public ChooseStepOrPhase {
            requireNonNull(player, "player");
            options = List.copyOf(options);
        }
    }

    /**
     * A player chooses a source of damage. {@link Selection.ChosenSource} refers to it.
     *
     * @param player who chooses
     * @param sources which sources are possible
     */
    @Rule("609.7a")
    record ChooseSource(Selection.OfPlayers player, ObjectFilter sources) implements Effect {
        public ChooseSource {
            requireNonNull(player, "player");
            requireNonNull(sources, "sources");
        }
    }

    /**
     * A player chooses cards. {@link Selection.ChosenCards} then refers to them.
     *
     * @param player who chooses
     * @param quantity how many
     * @param cards which cards
     * @param among the cards to choose from
     */
    @Rule("608.2d")
    record ChooseCards(Selection.OfPlayers player, Quantity quantity, ObjectFilter cards, Selection.OfObjects among)
            implements Effect {
        public ChooseCards {
            requireNonNull(player, "player");
            requireNonNull(quantity, "quantity");
            requireNonNull(cards, "cards");
            requireNonNull(among, "among");
        }
    }

    /**
     * A player looks at cards. {@link Selection.LookedAt} then refers to them.
     *
     * @param player who looks
     * @param cards the cards
     */
    @Rule("701.20e")
    record Look(Selection.OfPlayers player, Selection.OfObjects cards) implements Effect {
        public Look {
            requireNonNull(player, "player");
            requireNonNull(cards, "cards");
        }
    }

    /**
     * Players skip steps or phases of their turns, which is the same as doing nothing instead of them.
     *
     * @param players the players
     * @param what what they skip: the next one of a kind, or each one of a kind this turn
     */
    @Rule({"500.11", "614.10", "614.10a"})
    record Skip(Selection.OfPlayers players, Skipped what) implements Effect {
        public Skip {
            requireNonNull(players, "players");
            requireNonNull(what, "what");
        }
    }

    /**
     * Phases are added to the turn.
     *
     * @param after the phase that they directly follow
     * @param phases the phases, in order
     */
    @Rule("500.8")
    record AddPhases(PhaseReference after, List<Phase> phases) implements Effect {
        public AddPhases {
            requireNonNull(after, "after");
            phases = List.copyOf(phases);
        }
    }

    /**
     * The controller changes the target of a spell or ability to another legal one.
     *
     * @param spells the spell or ability, which has a single target
     */
    @Rule("115.7a")
    record ChangeTarget(Selection.OfObjects spells) implements Effect {
        public ChangeTarget {
            requireNonNull(spells, "spells");
        }
    }

    /**
     * Players flip coins. {@link Selection.WhoFlipped} refers to the results of the last flips. Unless the instructions
     * care only about heads and tails, each player calls a side for each coin, and wins or loses the flip.
     *
     * @param players the players
     * @param amount how many coins each of them flips
     */
    @Rule({"705.1", "705.2"})
    record FlipCoins(Selection.OfPlayers players, Amount amount) implements Effect {
        public FlipCoins {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
        }

        /**
         * Creates the effect by which each player flips one coin.
         *
         * @param players the players
         */
        public FlipCoins(Selection.OfPlayers players) {
            this(players, Amount.of(1));
        }
    }

    /**
     * A player ignores some of the coins that the player just flipped, as in "flip two coins and ignore one": those
     * flips have no result, and nobody wins or loses them.
     *
     * @param player the player, who chooses which coins
     * @param amount how many coins
     */
    @Rule({"614.6", "705.3"})
    record IgnoreCoins(Selection.OfPlayers player, Amount amount) implements Effect {
        public IgnoreCoins {
            requireNonNull(player, "player");
            requireNonNull(amount, "amount");
        }
    }

    /**
     * The spell or ability has no effect: nothing that its instructions say after this happens, as in "If you lose a
     * flip, Fiery Gambit has no effect".
     */
    @Rule({"101.3", "608.2c"})
    record HasNoEffect() implements Effect {}

    /**
     * Effects are repeated until a condition is true after them.
     *
     * @param effects the effects
     * @param until the condition
     */
    @Rule("608.2c")
    record Repeat(List<Effect> effects, Condition until) implements Effect {
        public Repeat {
            effects = List.copyOf(effects);
            requireNonNull(until, "until");
        }
    }

    /**
     * Each player in turn order follows effects, one player after the other. {@link Selection.CurrentPlayer} is that
     * player.
     *
     * @param first the player who begins
     * @param effects what each player does
     */
    @Rule({"101.4", "608.2f"})
    record EachInTurn(Selection.OfPlayers first, List<Effect> effects) implements Effect {
        public EachInTurn {
            requireNonNull(first, "first");
            effects = List.copyOf(effects);
        }
    }

    /**
     * The controllers of two permanents exchange control of them: each gains control of the permanent of the other.
     * Nothing happens unless both permanents are there.
     *
     * @param objects the two permanents
     */
    @Rule({"701.12a", "701.12b"})
    record ExchangeControl(Selection.OfObjects objects) implements Effect {
        public ExchangeControl {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Auras, Equipment or Fortifications are attached to an object: each is taken from where it is and put onto that
     * object. One that can't be attached to it doesn't move.
     *
     * @param objects what is attached
     * @param to the object that they are attached to
     */
    @Rule({"701.3a", "701.3b", "701.3c"})
    record Attach(Selection.OfObjects objects, Selection.OfObjects to) implements Effect {
        public Attach {
            requireNonNull(objects, "objects");
            requireNonNull(to, "to");
        }
    }

    /**
     * Equipment is unattached: it stays on the battlefield, and no longer equips anything.
     *
     * @param objects what is unattached
     */
    @Rule("701.3d")
    record Unattach(Selection.OfObjects objects) implements Effect {
        public Unattach {
            requireNonNull(objects, "objects");
        }
    }

    /**
     * Players guess whether something is true, as in "target opponent guesses whether a card with that name is in your
     * hand". {@link Condition.Guessed} then says how each of them guessed.
     *
     * @param players the players who guess
     * @param whether what they guess, which they need not be able to see
     */
    @Rule("608.2d")
    record Guess(Selection.OfPlayers players, Condition whether) implements Effect {
        public Guess {
            requireNonNull(players, "players");
            requireNonNull(whether, "whether");
        }
    }

    /**
     * Players take an extra turn, which is added directly after a turn. Of several extra turns, the one that was
     * created last is taken first.
     *
     * @param players the players
     * @param after the turn that the extra turns follow
     */
    @Rule("500.7")
    record TakeExtraTurn(Selection.OfPlayers players, TurnReference after) implements Effect {
        public TakeExtraTurn {
            requireNonNull(players, "players");
            requireNonNull(after, "after");
        }
    }

    /**
     * A player controls other players during a turn of theirs, as in "You control target player during that player's
     * next turn": the controller sees what they could see and makes all their choices and decisions. Of several such
     * effects on one player, the one that was created last works.
     *
     * @param controller who controls them
     * @param players the players who are controlled
     * @param during the turn of each of them during which they are controlled
     */
    @Rule({"724.1", "724.1a", "724.4", "724.5"})
    record ControlPlayer(Selection.OfPlayers controller, Selection.OfPlayers players, TurnReference during)
            implements Effect {
        public ControlPlayer {
            requireNonNull(controller, "controller");
            requireNonNull(players, "players");
            requireNonNull(during, "during");
        }
    }
}
