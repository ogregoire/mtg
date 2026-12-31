package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.mana.ManaChoice;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.WordKind;
import java.util.List;
import java.util.Set;

/** An instruction that is followed as a spell or ability resolves. */
@Rule("608.2c")
public sealed interface Effect {
    /**
     * An object deals damage to one or more groups at the same time.
     *
     * @param source what deals the damage
     * @param portions how much damage it deals, and to what
     */
    @Rule("120.1")
    record DealDamage(Selection.OfObjects source, List<DamagePortion> portions) implements Effect {
        public DealDamage {
            requireNonNull(source, "source");
            portions = List.copyOf(portions);
        }

        /**
         * Deals the same damage to everything that is selected.
         *
         * @param source what deals the damage
         * @param amount how much
         * @param recipients the objects and players
         */
        public DealDamage(Selection.OfObjects source, Amount amount, Selection recipients) {
            this(source, List.of(new DamagePortion(amount, recipients)));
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
     * Objects are put into a zone, as in "exile" and "return to its owner's hand".
     *
     * @param objects the objects
     * @param destination where they go
     */
    @Rule({"400.7", "701.13a"})
    record Move(Selection.OfObjects objects, Destination destination) implements Effect {
        public Move {
            requireNonNull(objects, "objects");
            requireNonNull(destination, "destination");
        }
    }

    /**
     * Players sacrifice permanents of their choice.
     *
     * @param players the players
     * @param quantity how many permanents each of them sacrifices
     * @param permanents which permanents
     */
    @Rule("701.21a")
    record Sacrifice(Selection.OfPlayers players, Quantity quantity, ObjectFilter permanents) implements Effect {
        public Sacrifice {
            requireNonNull(players, "players");
            requireNonNull(quantity, "quantity");
            requireNonNull(permanents, "permanents");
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
     * @param amount how many cards
     * @param method who or what decides which cards
     */
    @Rule("701.9a")
    record Discard(Selection.OfPlayers players, Amount amount, DiscardMethod method) implements Effect {
        public Discard {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
            requireNonNull(method, "method");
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
     * A player adds mana of one type to their mana pool.
     *
     * @param player the player
     * @param amount how much mana
     * @param mana which mana
     */
    @Rule("106.4")
    record AddMana(Selection.OfPlayers player, Amount amount, ManaChoice mana) implements Effect {
        public AddMana {
            requireNonNull(player, "player");
            requireNonNull(amount, "amount");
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
    record CreateTokens(Selection.OfPlayers players, Amount amount, TokenDefinition token) implements Effect {
        public CreateTokens {
            requireNonNull(players, "players");
            requireNonNull(amount, "amount");
            requireNonNull(token, "token");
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
     * A delayed triggered ability is created. It can refer to the targets of the spell or ability that creates it. The
     * targets of its own come after these.
     *
     * @param ability the ability
     * @param uses whether it triggers once, or every time this turn
     */
    @Rule({"603.7a", "603.7c"})
    record Delay(Ability.Triggered ability, Uses uses) implements Effect {
        public Delay {
            requireNonNull(ability, "ability");
            requireNonNull(uses, "uses");
        }
    }

    /**
     * A player may do something.
     *
     * @param player the player
     * @param effects what the player may do
     */
    @Rule("608.2d")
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
     * A player may pay a cost, and what happens depends on it.
     *
     * @param player who may pay
     * @param cost what to pay
     * @param ifPaid what happens if the player pays
     * @param otherwise what happens if the player does not pay
     */
    @Rule({"118.12", "118.12a"})
    record Pay(Selection.OfPlayers player, Cost cost, List<Effect> ifPaid, List<Effect> otherwise) implements Effect {
        public Pay {
            requireNonNull(player, "player");
            requireNonNull(cost, "cost");
            ifPaid = List.copyOf(ifPaid);
            otherwise = List.copyOf(otherwise);
        }

        /**
         * Something happens unless a player pays.
         *
         * @param player who may pay
         * @param cost what to pay
         * @param effects what happens if the player does not pay
         * @return the effect
         */
        public static Pay unless(Selection.OfPlayers player, Cost cost, List<Effect> effects) {
            return new Pay(player, cost, List.of(), effects);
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
     * Cards are shown to all players. {@link Selection.Revealed} then refers to them.
     *
     * @param cards the cards
     */
    @Rule("701.20a")
    record Reveal(Selection.OfObjects cards) implements Effect {
        public Reveal {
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
     * Players discard certain cards.
     *
     * @param players the players
     * @param cards the cards
     */
    @Rule("701.9a")
    record DiscardCards(Selection.OfPlayers players, Selection.OfObjects cards) implements Effect {
        public DiscardCards {
            requireNonNull(players, "players");
            requireNonNull(cards, "cards");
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
     * A player adds one mana of a color that permanents could produce.
     *
     * @param player the player
     * @param permanents the permanents
     */
    @Rule("106.7")
    record AddProducibleMana(Selection.OfPlayers player, ObjectFilter permanents) implements Effect {
        public AddProducibleMana {
            requireNonNull(player, "player");
            requireNonNull(permanents, "permanents");
        }
    }

    /**
     * Players skip their next phase of a kind.
     *
     * @param players the players
     * @param phase the phase
     */
    @Rule({"500.11", "614.10a"})
    record SkipPhase(Selection.OfPlayers players, Phase phase) implements Effect {
        public SkipPhase {
            requireNonNull(players, "players");
            requireNonNull(phase, "phase");
        }
    }

    /**
     * Phases are added after this main phase.
     *
     * @param phases the phases, in order
     */
    @Rule("500.8")
    record AddPhases(List<Phase> phases) implements Effect {
        public AddPhases {
            phases = List.copyOf(phases);
        }
    }

    /**
     * A source deals damage that its controller divided among the targets on casting the spell.
     *
     * @param source the source
     * @param total the damage to divide
     * @param targets the targets
     */
    @Rule("601.2d")
    record DealDividedDamage(Selection.OfObjects source, Amount total, Selection.Target targets) implements Effect {
        public DealDividedDamage {
            requireNonNull(source, "source");
            requireNonNull(total, "total");
            requireNonNull(targets, "targets");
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
     * Players flip a coin. {@link Selection.WhoFlipped} refers to the results of the last flips.
     *
     * @param players the players
     */
    @Rule("705.1")
    record FlipCoins(Selection.OfPlayers players) implements Effect {
        public FlipCoins {
            requireNonNull(players, "players");
        }
    }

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
     * Each player in turn order follows effects, one player after the other. {@link Selection.Current} is that player.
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
     * A player chooses a word and another one of the same kind to replace it. {@link Modification.ReplaceChosenWord}
     * uses them.
     *
     * @param player who chooses
     * @param kinds the words to choose from
     */
    @Rule({"608.2d", "612.2"})
    record ChooseWords(Selection.OfPlayers player, Set<WordKind> kinds) implements Effect {
        public ChooseWords {
            requireNonNull(player, "player");
            kinds = setCopy(kinds);
        }
    }
}
