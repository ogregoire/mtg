package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CreatureType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * What a spell or ability refers to besides its targets and its event. A permanent remembers what its controller chose
 * as it entered, and a card in exile how it was exiled.
 *
 * @param values what is remembered
 */
@Rule({"603.7c", "607.2d", "608.2c", "609.7a"})
public record Memory(Map<Key<?>, Object> values) {
    /** Nothing to remember. */
    public static final Memory NONE = new Memory(Map.of());

    /** For a delayed triggered ability, the event of the ability that created it, if any. */
    @Rule("603.7c")
    public static final Key<Optional<GameEvent>> EARLIER = new Key<>("earlier", Optional.empty());

    /** The cards that the last search found. */
    @Rule("701.23a")
    public static final Key<List<ObjectId>> FOUND = new Key<>("found", List.of());

    /** The cards that were last revealed. */
    @Rule("701.20a")
    public static final Key<List<ObjectId>> REVEALED = new Key<>("revealed", List.of());

    /** The cards that ended the last revealing of cards until a card of a kind was revealed. */
    @Rule({"608.2c", "701.20a"})
    public static final Key<List<ObjectId>> LAST_REVEALED = new Key<>("last revealed", List.of());

    /** The cards that a player last looked at. */
    @Rule("701.20e")
    public static final Key<List<ObjectId>> LOOKED_AT = new Key<>("looked at", List.of());

    /** The cards that a player last chose. */
    @Rule("707.12")
    public static final Key<List<ObjectId>> COPIES = new Key<>("copies", List.of());

    @Rule("608.2d")
    public static final Key<List<ObjectId>> CHOSEN_CARDS = new Key<>("chosen cards", List.of());

    /** What was sacrificed to pay for the spell or ability. */
    public static final Key<List<ObjectId>> SACRIFICED = new Key<>("sacrificed", List.of());

    /** The chosen source of damage, and the permanent that this spell became. */
    @Rule("609.7a")
    public static final Key<List<ObjectId>> SOURCES = new Key<>("sources", List.of());

    /** The subjects of the instructions, with those of the spell or ability that created a delayed ability first. */
    @Rule({"115.1", "603.7c", "608.2c"})
    public static final Key<List<Mention>> MENTIONS = new Key<>("mentions", List.of());

    /** The subjects that are not targets and that the instructions already used, by their position. */
    @Rule("608.2c")
    public static final Key<Map<Integer, List<Subject>>> FIXED = new Key<>("fixed", Map.of());

    /** What the chosen source of damage had to be like, which is checked again when it would deal damage. */
    @Rule("609.7b")
    public static final Key<Optional<ObjectFilter>> KIND_OF_SOURCE = new Key<>("kind of source", Optional.empty());

    /** The color that a player chose. */
    @Rule({"105.4", "607.2d"})
    public static final Key<Optional<Color>> CHOSEN_COLOR = new Key<>("chosen color", Optional.empty());

    /** The creature type that a player chose. */
    @Rule({"205.3m", "607.2d"})
    public static final Key<Optional<CreatureType>> CHOSEN_CREATURE_TYPE =
            new Key<>("chosen creature type", Optional.empty());

    /** The card name that a player chose. */
    @Rule({"201.4", "607.2d"})
    public static final Key<Optional<Named>> CHOSEN_CARD_NAME = new Key<>("chosen card name", Optional.empty());

    /** The objects or players, of several, that the words are applied to; one of them, unless they act together. */
    @Rule({"101.4", "608.2f"})
    public static final Key<List<Subject>> CURRENT = new Key<>("current", List.of());

    /** What the source was attached to when an effect started that keeps protecting it. */
    @Rule({"611.2c", "701.19a"})
    public static final Key<Optional<Subject>> ATTACHED = new Key<>("attached", Optional.empty());

    /**
     * For an ability that triggered when a creature blocked, the creature on the other side of the block than the
     * source of the ability, or than what the source was attached to, as it was when the ability triggered.
     */
    @Rule({"509.3d", "608.2h"})
    public static final Key<Optional<ObjectId>> OTHER_CREATURE = new Key<>("other creature", Optional.empty());

    /** What was put into each zone. */
    public static final Key<Map<Zone, List<ObjectId>>> MOVED = new Key<>("moved", Map.of());

    /** The cards that the last instruction that exiled cards put into exile. */
    @Rule("608.2c")
    public static final Key<List<ObjectId>> JUST_EXILED = new Key<>("just exiled", List.of());

    /** The player who exiled each card that the instructions exiled. */
    @Rule("608.2c")
    public static final Key<Map<ObjectId, PlayerId>> EXILERS = new Key<>("exilers", Map.of());

    /** The players who exiled the cards that were last found tied. */
    @Rule("608.2c")
    public static final Key<List<PlayerId>> TIED = new Key<>("tied", List.of());

    /** How something is divided among the targets. */
    @Rule("601.2d")
    public static final Key<Map<Subject, Integer>> DIVISION = new Key<>("division", Map.of());

    /** The coins of the last flips. */
    @Rule("705.2")
    public static final Key<List<Coin>> COINS = new Key<>("coins", List.of());

    /** Every coin that was flipped while the instructions were followed. */
    @Rule("705.2")
    public static final Key<List<Coin>> FLIPS = new Key<>("flips", List.of());

    /** For effects that happen instead of a coin flip, whether the player calls a side for that flip. */
    @Rule({"614.6", "705.2"})
    public static final Key<Optional<Boolean>> REPLACED_FLIP = new Key<>("replaced flip", Optional.empty());

    /** For effects that happen instead of a coin flip, the coins that were flipped, which are its result. */
    @Rule({"614.6", "705.3"})
    public static final Key<List<Toss>> TOSSED = new Key<>("tossed", List.of());

    /** The step or phase that a player chose. */
    @Rule("608.2d")
    public static final Key<Optional<TurnPeriod>> CHOSEN_STEP_OR_PHASE =
            new Key<>("chosen step or phase", Optional.empty());

    /** Whether each player who last guessed something guessed right. */
    @Rule("608.2d")
    public static final Key<Map<PlayerId, Boolean>> GUESSES = new Key<>("guesses", Map.of());

    /** The word to replace in a text, and the one that replaces it. */
    @Rule("615.5")
    public static final Key<Optional<Integer>> PREVENTED = new Key<>("prevented", Optional.empty());

    @Rule("612.2")
    public static final Key<List<Object>> WORDS = new Key<>("words", List.of());

    /** The tokens that the instructions created. */
    @Rule({"111.1", "608.2c"})
    public static final Key<List<ObjectId>> CREATED = new Key<>("created", List.of());

    /** How many counters the instructions removed. */
    @Rule({"122.1", "608.2c"})
    public static final Key<Integer> REMOVED_COUNTERS = new Key<>("removed counters", 0);

    /** How many events the game had seen when the instructions began, so that what follows happened "this way". */
    @Rule("608.2c")
    public static final Key<Optional<Integer>> SINCE = new Key<>("since", Optional.empty());

    /** Whether the value of X was chosen, as the spell or ability was announced or as it resolves. */
    @Rule({"107.3a", "107.3f"})
    public static final Key<Boolean> X_CHOSEN = new Key<>("x chosen", false);

    /** For a spell, and for the permanent that it became, who cast it. */
    @Rule({"400.7d", "601.2a"})
    public static final Key<Optional<PlayerId>> CAST_BY = new Key<>("cast by", Optional.empty());

    /** For a spell, and for the permanent that it became, the zone that it was cast from. */
    @Rule({"400.7d", "601.2a"})
    public static final Key<Optional<Zone>> CAST_FROM = new Key<>("cast from", Optional.empty());

    /** For a card in exile, whether it was exiled face down and not turned face up since. */
    @Rule({"110.5d", "406.3"})
    public static final Key<Boolean> FACE_DOWN = new Key<>("face down", false);

    /** For a card in exile, the player who exiled it, if an effect or a cost had a player exile it. */
    @Rule({"406.2", "607.2b"})
    public static final Key<Optional<PlayerId>> EXILED_BY = new Key<>("exiled by", Optional.empty());

    /**
     * For a card that was exiled face down, the players who were allowed to look at it at some time: they may go on
     * looking at it until it leaves exile.
     */
    @Rule("406.3")
    public static final Key<Set<PlayerId>> LOOKERS = new Key<>("lookers", Set.of());

    public Memory {
        values = mapCopy(values);
    }

    /**
     * Returns something that is remembered.
     *
     * @param key what to return
     * @param <T> its type
     * @return the value, or the initial one
     */
    @SuppressWarnings("unchecked")
    public <T> T get(Key<T> key) {
        return (T) values.getOrDefault(key, key.initial());
    }

    /**
     * Remembers something else.
     *
     * @param key what to change
     * @param value its new value
     * @param <T> its type
     * @return the changed memory
     */
    public <T> Memory with(Key<T> key, T value) {
        var all = new LinkedHashMap<Key<?>, Object>(values);
        all.put(key, value);
        return new Memory(all);
    }

    /**
     * Something that can be remembered.
     *
     * @param name the name
     * @param initial the value when nothing is remembered
     * @param <T> the type of the value
     */
    public record Key<T>(String name, T initial) {
        public Key {
            requireNonNull(name, "name");
            requireNonNull(initial, "initial");
        }
    }
}
