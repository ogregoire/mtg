package be.imgn.mtg.engine.state;

import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.CoinSide;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The complete state of one game. Everything in it is immutable, so a snapshot of it is cheap. */
public final class GameState {
    private static final int STARTING_LIFE = 20;

    private final Chance chance;
    private final List<PlayerId> seats;
    private final Map<PlayerId, PlayerState> players = new LinkedHashMap<>();
    private final Map<ObjectId, GameObject> objects = new LinkedHashMap<>();
    private final Map<Zone, List<ObjectId>> zones = new EnumMap<>(Zone.class);
    private final Map<ObjectId, ObjectView> lastKnown = new LinkedHashMap<>();
    private final List<ResolvedEffect> effects = new ArrayList<>();
    private final List<ResolvedRule> rules = new ArrayList<>();
    private final List<DelayedTrigger> delayed = new ArrayList<>();
    private final List<PendingTrigger> pending = new ArrayList<>();
    private final List<PastEvent> history = new ArrayList<>();
    private final Map<ObjectId, PlayerId> controllers = new LinkedHashMap<>();
    private final Set<ObjectId> steady = new LinkedHashSet<>();
    private final Map<Object, Integer> activations = new LinkedHashMap<>();
    private final List<Skip> skips = new ArrayList<>();
    private final List<Showing> showings = new ArrayList<>();
    private final Map<ObjectId, List<ObjectId>> exiledWith = new LinkedHashMap<>();
    private final List<PlayerId> extraTurns = new ArrayList<>();
    private final List<Toss> tossed = new ArrayList<>();
    private final List<PlayerId> regularTurn = new ArrayList<>();
    private final Map<PlayerId, Integer> handsAsTurnBegan = new LinkedHashMap<>();
    private final Map<PlayerId, PlayerId> comingPlayerControl = new LinkedHashMap<>();
    private final Map<PlayerId, PlayerId> playerControl = new LinkedHashMap<>();
    private Set<ObjectId> firstStrikers = Set.of();
    private Optional<PlayerId> cause = Optional.empty();
    private int damageSteps;
    private Optional<PlayerId> priority = Optional.empty();
    private int passes;
    private Turn turn;
    private int lastObject;
    private long lastTimestamp;
    private int randomUses;
    private int coinFlips;
    private long lastVersion;
    private long version;

    /**
     * Creates the state of a game that is about to start.
     *
     * @param players the players in turn order, of whom the first one takes the first turn
     * @param seed decides everything random in the game
     */
    @Rule({"103.4", "103.8"})
    public GameState(List<PlayerId> players, long seed) {
        this(players, Chance.seeded(seed));
    }

    /**
     * Creates the state of a game that is about to start.
     *
     * @param players the players in turn order, of whom the first one takes the first turn
     * @param chance decides everything random in the game
     */
    @Rule({"103.4", "103.8"})
    public GameState(List<PlayerId> players, Chance chance) {
        this.seats = List.copyOf(players);
        this.chance = requireNonNull(chance, "chance");
        this.turn = new Turn(0, players.getFirst(), TurnPart.CLEANUP);
        for (var player : players) {
            this.players.put(player, new PlayerState(STARTING_LIFE, Map.of(), 0, false));
        }
        for (var zone : Zone.values()) {
            zones.put(zone, new ArrayList<>());
        }
    }

    /**
     * Returns everyone who started the game.
     *
     * @return the players, in turn order
     */
    public List<PlayerId> seats() {
        return seats;
    }

    /**
     * Returns the players who are still in the game.
     *
     * @return the players, in turn order
     */
    public List<PlayerId> players() {
        return List.copyOf(players.keySet());
    }

    /**
     * Returns the players who are still in the game, in the order in which they make simultaneous choices.
     *
     * @return the active player, and then the others in turn order
     */
    @Rule("101.4")
    public List<PlayerId> playersFromActive() {
        return playersFrom(turn.activePlayer());
    }

    /**
     * Returns the players who are still in the game, starting at a certain seat.
     *
     * @param first the player to start with, who can have left the game
     * @return the players, in turn order
     */
    public List<PlayerId> playersFrom(PlayerId first) {
        var start = seats.indexOf(first);
        var ordered = new ArrayList<>(seats.subList(start, seats.size()));
        ordered.addAll(seats.subList(0, start));
        ordered.retainAll(players.keySet());
        return ordered;
    }

    /**
     * Returns a player who is still in the game.
     *
     * @param id the player
     * @return the player
     * @throws IllegalArgumentException if the player left the game
     */
    public PlayerState player(PlayerId id) {
        var player = players.get(id);
        if (player == null) {
            throw new IllegalArgumentException(id + " is not in the game");
        }
        return player;
    }

    /**
     * Changes a player who is still in the game.
     *
     * @param id the player
     * @param change what changes
     */
    public void updatePlayer(PlayerId id, UnaryOperator<PlayerState> change) {
        players.put(id, change.apply(player(id)));
        changed();
    }

    /**
     * Removes a player from the game, without anything that belongs to that player.
     *
     * @param id the player
     */
    public void removePlayer(PlayerId id) {
        players.remove(id);
        changed();
    }

    /**
     * Returns where the game is in the course of the turns.
     *
     * @return the turn and its current part
     */
    public Turn turn() {
        return turn;
    }

    /**
     * Moves the game to another moment.
     *
     * @param newTurn the turn and its current part
     */
    @Rule("500.1")
    public void setTurn(Turn newTurn) {
        if (turn == null || turn.number() != newTurn.number()) {
            handsAsTurnBegan.clear();
            players.keySet()
                    .forEach(player ->
                            handsAsTurnBegan.put(player, zone(Zone.HAND, player).size()));
        }
        turn = newTurn;
        changed();
    }

    /**
     * Returns how many cards a player had in hand as the current turn began.
     *
     * @param player the player
     * @return the number of cards
     */
    @Rule({"402.1", "608.2i"})
    public int cardsInHandAsTurnBegan(PlayerId player) {
        return handsAsTurnBegan.getOrDefault(player, 0);
    }

    /**
     * Returns all objects.
     *
     * @return the objects, from the oldest to the newest
     */
    public List<GameObject> objects() {
        return List.copyOf(objects.values());
    }

    /**
     * Returns an object that exists.
     *
     * @param id its identifier
     * @return the object, or empty if it ceased to exist
     */
    public Optional<GameObject> object(ObjectId id) {
        return Optional.ofNullable(objects.get(id));
    }

    /**
     * Returns the objects of a shared zone, in order. The top of the stack is the last one.
     *
     * @param zone the zone
     * @return the objects
     */
    @Rule({"400.1", "400.5", "405.2"})
    public List<ObjectId> zone(Zone zone) {
        return List.copyOf(zones.getOrDefault(zone, List.of()));
    }

    /**
     * Returns the objects of a player's own zone, in order. The top of a library is the first one, and the top of a
     * graveyard the last one.
     *
     * @param zone the zone
     * @param owner the player
     * @return the objects
     */
    @Rule({"400.1", "400.5"})
    public List<ObjectId> zone(Zone zone, PlayerId owner) {
        return zone(zone).stream()
                .filter(id -> objects.containsKey(id) && objects.get(id).owner().equals(owner))
                .toList();
    }

    /**
     * Creates an object, after all others in its zone.
     *
     * @param nature what it is
     * @param owner its owner
     * @param controller its controller, or its owner if nobody controls it
     * @param zone where it is
     * @return the new object
     */
    @Rule({"400.7", "613.7d"})
    public GameObject create(Nature nature, PlayerId owner, PlayerId controller, Zone zone) {
        lastObject++;
        var object = new GameObject(
                new ObjectId(lastObject),
                nature,
                owner,
                controller,
                zone,
                nextTimestamp(),
                Map.of(),
                Announcement.NONE,
                Status.INITIAL);
        objects.put(object.id(), object);
        order(zone).add(object.id());
        changed();
        return object;
    }

    /**
     * Moves an object before all others in its zone, such as to the top of a library.
     *
     * @param object the object
     */
    @Rule("400.5")
    public void putFirst(GameObject object) {
        order(object.zone()).remove(object.id());
        order(object.zone()).addFirst(object.id());
    }

    /**
     * Puts the cards of a library in a random order.
     *
     * @param owner whose library
     */
    @Rule("701.24a")
    public void shuffle(PlayerId owner) {
        var library = new ArrayList<>(zone(Zone.LIBRARY, owner));
        for (var last = library.size() - 1; last > 0; last--) {
            Collections.swap(library, last, random(last + 1));
        }
        order(Zone.LIBRARY).removeAll(library);
        order(Zone.LIBRARY).addAll(library);
    }

    /**
     * Returns a random number. The same chance and the same course of the game always give the same numbers.
     *
     * @param bound the number of possible results
     * @return a number from 0 up to, but not including, the bound
     */
    public int random(int bound) {
        randomUses++;
        changed();
        return chance.number(randomUses, bound);
    }

    /**
     * Returns how many coins were flipped in the game.
     *
     * @return the number of flips
     */
    @Rule("705.1")
    public int coinFlips() {
        return coinFlips;
    }

    /**
     * Flips a coin. The same chance and the same course of the game always give the same sides.
     *
     * @return the side that the coin shows
     */
    @Rule("705.1")
    public CoinSide flip() {
        randomUses++;
        coinFlips++;
        changed();
        return chance.coin(coinFlips, randomUses);
    }

    /**
     * Makes a card in a library a new object in the same place, because the library was reordered.
     *
     * @param last the card as it was
     */
    @Rule("701.20d")
    public void renew(ObjectView last) {
        var library = order(Zone.LIBRARY);
        var place = library.indexOf(last.id());
        var object = last.object();
        remove(last);
        create(object.nature(), object.owner(), object.owner(), Zone.LIBRARY);
        library.add(place, library.removeLast());
    }

    /**
     * Returns the cards in hidden zones that players see now because of a spell or ability.
     *
     * @return the cards, with the players who see them
     */
    @Rule({"701.20a", "701.20e"})
    public List<Showing> showings() {
        return List.copyOf(showings);
    }

    /**
     * Shows a card to players.
     *
     * @param showing the card and the players
     */
    @Rule({"701.20a", "701.20e"})
    public void show(Showing showing) {
        showings.add(showing);
    }

    /**
     * Stops showing cards that were shown for an effect that is complete.
     *
     * @param kept the cards that are still shown, as far as they are the same objects
     */
    @Rule("701.20a")
    public void keepShowing(List<Showing> kept) {
        showings.retainAll(kept);
    }

    private List<ObjectId> order(Zone zone) {
        return zones.computeIfAbsent(zone, _ -> new ArrayList<>());
    }

    /**
     * Replaces an object by a changed version of itself.
     *
     * @param object the changed object
     * @throws IllegalArgumentException if the object does not exist
     */
    public void update(GameObject object) {
        if (objects.replace(object.id(), object) == null) {
            throw new IllegalArgumentException(object.id() + " does not exist");
        }
        changed();
    }

    /**
     * Removes an object and remembers how it looked.
     *
     * @param last the object as it last existed
     */
    @Rule("113.7a")
    public void remove(ObjectView last) {
        objects.remove(last.id());
        order(last.object().zone()).remove(last.id());
        controllers.remove(last.id());
        steady.remove(last.id());
        showings.removeIf(
                showing -> showing.card().equals(last.id()) || showing.until().equals(Optional.of(last.id())));
        lastKnown.put(last.id(), last);
        changed();
    }

    /**
     * Remembers that the abilities of an object exiled a card. The object that it becomes in another zone is a new
     * object, which exiled nothing, but an ability of the old one that is still on the stack keeps finding its cards.
     *
     * @param source the object, which still exists
     * @param card the card in exile
     */
    @Rule({"400.7", "607.2a", "608.2h"})
    public void exiledWith(ObjectId source, ObjectId card) {
        if (objects.containsKey(source)) {
            exiledWith.merge(
                    source,
                    List.of(card),
                    (before, added) ->
                            Stream.concat(before.stream(), added.stream()).toList());
            changed();
        }
    }

    /**
     * Returns the cards that the abilities of an object exiled and that are still in exile, in the order in which they
     * were exiled. A card that left exile became a new object.
     *
     * @param source the object
     * @return the cards
     */
    @Rule({"400.7", "607.2a"})
    public List<ObjectId> exiledWith(ObjectId source) {
        return exiledWith.getOrDefault(source, List.of()).stream()
                .filter(card ->
                        object(card).filter(found -> found.zone() == Zone.EXILE).isPresent())
                .toList();
    }

    /**
     * Returns the last known information about an object that no longer exists.
     *
     * @param id its identifier
     * @return the object as it last existed, or empty if it still exists
     */
    @Rule("113.7a")
    public Optional<ObjectView> lastKnown(ObjectId id) {
        return Optional.ofNullable(lastKnown.get(id));
    }

    /**
     * Returns the effects of resolved spells and abilities on characteristics and controllers.
     *
     * @return the effects, from the oldest to the newest
     */
    public List<ResolvedEffect> effects() {
        return List.copyOf(effects);
    }

    /**
     * Starts a continuous effect on characteristics or controllers.
     *
     * @param effect the effect
     */
    public void start(ResolvedEffect effect) {
        effects.add(effect);
        changed();
    }

    /**
     * Starts a continuous effect that changes rules or replaces events.
     *
     * @param rule the effect
     */
    public void start(ResolvedRule rule) {
        rules.add(rule);
    }

    /**
     * Returns the other continuous effects of resolved spells and abilities.
     *
     * @return the effects, from the oldest to the newest
     */
    public List<ResolvedRule> rules() {
        return List.copyOf(rules);
    }

    /**
     * Uses a part of a continuous effect, which ends when nothing remains of it.
     *
     * @param timestamp the timestamp of the effect
     * @param used how much of it is used
     */
    @Rule({"615.3", "615.7"})
    public void use(long timestamp, int used) {
        rules.replaceAll(rule -> rule.timestamp() == timestamp ? rule.without(used) : rule);
        rules.removeIf(rule -> rule.remaining() <= 0);
    }

    /**
     * Ends continuous effects.
     *
     * @param ended decides from the lifetime of an effect whether it ends
     */
    public void end(Predicate<Lifetime> ended) {
        var changed = effects.removeIf(effect -> ended.test(effect.lifetime()));
        changed |= rules.removeIf(rule -> ended.test(rule.lifetime()));
        if (changed) {
            changed();
        }
    }

    /**
     * Ends continuous effects that change the rules of the game.
     *
     * @param ended decides whether an effect ends
     */
    @Rule("611.2a")
    public void endRules(Predicate<ResolvedRule> ended) {
        if (rules.removeIf(ended)) {
            changed();
        }
    }

    /**
     * Returns the delayed triggered abilities that wait for their event.
     *
     * @return the abilities
     */
    public List<DelayedTrigger> delayed() {
        return List.copyOf(delayed);
    }

    /**
     * Adds a delayed triggered ability.
     *
     * @param trigger the ability
     */
    @Rule("603.7a")
    public void delay(DelayedTrigger trigger) {
        delayed.add(trigger);
    }

    /**
     * Removes a delayed triggered ability.
     *
     * @param trigger the ability
     */
    public void cancel(DelayedTrigger trigger) {
        delayed.remove(trigger);
    }

    /**
     * Adds an ability that triggered.
     *
     * @param trigger the ability
     */
    @Rule("603.2")
    public void trigger(PendingTrigger trigger) {
        pending.add(trigger);
    }

    /**
     * Returns the abilities that triggered and are not on the stack yet.
     *
     * @return the abilities
     */
    @Rule("603.3")
    public List<PendingTrigger> pending() {
        return List.copyOf(pending);
    }

    /**
     * Returns the abilities that triggered and are not on the stack yet, and forgets them.
     *
     * @return the abilities
     */
    @Rule("603.3")
    public List<PendingTrigger> takePending() {
        var taken = List.copyOf(pending);
        pending.clear();
        return taken;
    }

    /**
     * Returns whether abilities triggered that are not on the stack yet.
     *
     * @return whether there are any
     */
    public boolean hasPending() {
        return !pending.isEmpty();
    }

    /**
     * Returns everything that happened in the game.
     *
     * @return the events, from the first to the last
     */
    public List<PastEvent> history() {
        return List.copyOf(history);
    }

    /**
     * Returns how many events the game has seen.
     *
     * @return the length of the history
     */
    public int historyLength() {
        return history.size();
    }

    /**
     * Returns the events after the first ones.
     *
     * @param length how many events to leave out
     * @return the later events, in order
     */
    @Rule("608.2c")
    public Stream<GameEvent> historySince(int length) {
        return history.stream().skip(length).map(PastEvent::event);
    }

    /**
     * Records that something happened, during the current turn.
     *
     * @param event the event
     */
    public void record(GameEvent event) {
        history.add(new PastEvent(turn.number(), event));
        changed();
    }

    /**
     * Remembers who controls a permanent now.
     *
     * @param object the permanent
     * @param controller its controller
     * @return whether another player controlled it before
     */
    @Rule("302.6")
    public boolean controls(ObjectId object, PlayerId controller) {
        var previous = controllers.put(object, controller);
        var changed = previous != null && !previous.equals(controller);
        if (changed) {
            steady.remove(object);
        }
        return changed;
    }

    /**
     * Remembers that a turn of the controller of permanents began.
     *
     * @param permanents all permanents that the active player controls
     */
    @Rule("302.6")
    public void beganTurnWith(Collection<ObjectId> permanents) {
        steady.addAll(permanents);
    }

    /**
     * Returns whether a permanent has been under its controller's control since the start of their most recent turn.
     *
     * @param object the permanent
     * @return whether it has
     */
    @Rule("302.6")
    public boolean isSteady(ObjectId object) {
        return steady.contains(object);
    }

    /**
     * Returns how often an ability was activated this turn.
     *
     * @param key identifies the ability of an object
     * @return the number of times
     */
    @Rule("602.5b")
    public int activations(Object key) {
        return activations.getOrDefault(key, 0);
    }

    /**
     * Counts an activation of an ability.
     *
     * @param key identifies the ability of an object
     */
    @Rule("602.5b")
    public void activated(Object key) {
        activations.merge(key, 1, Integer::sum);
    }

    /** Forgets how often abilities were activated, because a new turn begins. */
    @Rule("602.5b")
    public void forgetActivations() {
        activations.clear();
    }

    /**
     * Returns the creatures that had first strike or double strike as the first combat damage step began.
     *
     * @return the creatures, or none if there was no such step in this combat
     */
    @Rule("510.4")
    public Set<ObjectId> firstStrikers() {
        return firstStrikers;
    }

    /**
     * Returns how many combat damage steps there have been in this combat.
     *
     * @return the number of steps
     */
    @Rule("510.4")
    public int damageSteps() {
        return damageSteps;
    }

    /**
     * Remembers that a combat damage step began, or that combat ended.
     *
     * @param number how many steps there have been in this combat, or 0 if it ended
     * @param creatures the creatures that had first strike or double strike as the first one began
     */
    @Rule("510.4")
    public void setDamageSteps(int number, Set<ObjectId> creatures) {
        damageSteps = number;
        firstStrikers = Set.copyOf(creatures);
    }

    /**
     * Returns who has priority.
     *
     * @return the player, or empty if nobody has
     */
    @Rule("117.1")
    public Optional<PlayerId> priority() {
        return priority;
    }

    /**
     * Gives priority to a player.
     *
     * @param player the player, or empty to take it away
     */
    @Rule("117.3")
    public void setPriority(Optional<PlayerId> player) {
        priority = player;
    }

    /**
     * Returns how many players have passed in succession.
     *
     * @return the number of players
     */
    @Rule("117.4")
    public int passes() {
        return passes;
    }

    /**
     * Counts the players who passed in succession.
     *
     * @param newPasses the number of players
     */
    @Rule("117.4")
    public void setPasses(int newPasses) {
        passes = newPasses;
    }

    /**
     * Lets the effects on a permanent spell continue on the permanent that it became.
     *
     * @param spell the spell
     * @param permanent the permanent
     */
    @Rule({"400.7a", "609.7a"})
    public void continueOn(ObjectId spell, ObjectId permanent) {
        effects.replaceAll(effect -> effect.objects().contains(spell)
                ? new ResolvedEffect(
                        effect.timestamp(),
                        effect.objects().stream()
                                .map(object -> object.equals(spell) ? permanent : object)
                                .collect(Collectors.toSet()),
                        effect.changes(),
                        effect.lifetime())
                : effect);
        rules.replaceAll(rule -> rule.continuingOn(spell, permanent));
        changed();
    }

    /**
     * Ends the effects that give a player control of objects or of players.
     *
     * @param player the player, who leaves the game
     */
    @Rule("800.4a")
    public void endControl(PlayerId player) {
        for (var control : List.of(comingPlayerControl, playerControl)) {
            control.remove(player);
            control.values().removeIf(player::equals);
        }
        var control = new Change.SetController(player);
        effects.replaceAll(effect -> new ResolvedEffect(
                effect.timestamp(),
                effect.objects(),
                effect.changes().stream()
                        .filter(change -> !change.equals(control))
                        .toList(),
                effect.lifetime()));
        changed();
    }

    /**
     * Returns a timestamp that is later than all others.
     *
     * @return the timestamp
     */
    @Rule("613.7")
    public long nextTimestamp() {
        lastTimestamp++;
        return lastTimestamp;
    }

    private void changed() {
        lastVersion++;
        version = lastVersion;
    }

    /**
     * Returns a number that identifies everything that determines how objects look: the objects, the players, the turn,
     * the history and the effects on characteristics.
     *
     * @return the number, which is the same again after a return to a snapshot
     */
    public long version() {
        return version;
    }

    /**
     * Returns the events of a period.
     *
     * @param period the period
     * @return the events, in order
     */
    @Rule("608.2i")
    public Stream<GameEvent> historyOf(Period period) {
        return history.stream()
                .filter(past -> switch (period) {
                    case THIS_TURN -> past.turn() == turn.number();
                    case LAST_TURN -> past.turn() == turn.number() - 1;
                    case THIS_GAME -> true;
                    case THIS_WAY ->
                        throw new IllegalArgumentException("only the instructions know what happened this way");
                })
                .map(PastEvent::event);
    }

    /**
     * Makes a player skip steps or phases of a kind.
     *
     * @param player the player
     * @param part the step or phase
     * @param eachThisTurn whether the player skips each of them during the current turn, and not the next one only
     */
    @Rule({"614.10", "614.10a"})
    public void skip(PlayerId player, TurnPeriod part, boolean eachThisTurn) {
        skips.add(new Skip(player, part, eachThisTurn ? Optional.of(turn.number()) : Optional.empty()));
    }

    /**
     * Returns whether a player skips a step or phase that would begin now. An effect that skips the next one of a kind
     * is used up by it. An effect about a turn that is over is forgotten.
     *
     * @param player the player
     * @param part the step, or the phase without steps, that would begin
     * @param isPhase whether its phase would begin with it
     * @return whether it is skipped
     */
    @Rule({"614.10", "614.10a"})
    public boolean skips(PlayerId player, TurnPart part, boolean isPhase) {
        skips.removeIf(
                skip -> skip.turn().filter(number -> number != turn.number()).isPresent());
        var found = skips.stream()
                .filter(skip -> skip.player().equals(player) && skip.isAbout(part, isPhase))
                .findFirst();
        found.filter(skip -> skip.turn().isEmpty()).ifPresent(skips::remove);
        return found.isPresent();
    }

    /**
     * Gives a player an extra turn after the current one, before the extra turns that exist already.
     *
     * @param player the player
     */
    @Rule("500.7")
    public void addExtraTurn(PlayerId player) {
        extraTurns.add(player);
    }

    /**
     * Returns who takes the extra turn that was created last, if there is one, and takes it away. The extra turn of a
     * player who left the game does not exist.
     *
     * @return the player
     */
    @Rule({"500.7", "800.4a"})
    public Optional<PlayerId> takeExtraTurn() {
        extraTurns.retainAll(players.keySet());
        return extraTurns.isEmpty() ? Optional.empty() : Optional.of(extraTurns.removeLast());
    }

    /**
     * Lets a player control a player during the next turn that the controlled player actually takes. It overwrites an
     * effect that was waiting for that turn. A player can be given control of themselves.
     *
     * @param controller who controls
     * @param controlled who is controlled
     */
    @Rule({"724.1", "724.1a", "724.1b", "724.9"})
    public void controlDuringNextTurn(PlayerId controller, PlayerId controlled) {
        comingPlayerControl.put(controlled, controller);
        changed();
    }

    /**
     * Begins a turn for the control of players: the control of the turn before ends, and the effect that waited for a
     * turn of this player starts. It lasts until the next turn begins, so through the cleanup step.
     *
     * @param active whose turn begins
     */
    @Rule({"724.1", "724.1b"})
    public void beginTurnUnderControl(PlayerId active) {
        playerControl.clear();
        Optional.ofNullable(comingPlayerControl.remove(active))
                .ifPresent(controller -> playerControl.put(active, controller));
        changed();
    }

    /**
     * Returns who makes the choices and decisions that a player is allowed or told to make: the player who controls
     * them now, or else the player. Every such decision is still the decision of the player who is named here, made
     * with that player's own resources. Conceding is not one of them: only the player can do that.
     *
     * @param player the player who has something to decide
     * @return who decides it
     */
    @Rule({"724.5", "724.5a", "724.6", "724.8", "724.9"})
    public PlayerId decider(PlayerId player) {
        return playerControl.getOrDefault(player, player);
    }

    /**
     * Returns the players whose decisions a player makes: the player, and those whom that player controls now. A player
     * who is controlled by another player still makes no decision, but sees everything as before.
     *
     * @param controller the player
     * @return the player, then the controlled players
     */
    @Rule({"724.4", "724.8"})
    public List<PlayerId> controlledBy(PlayerId controller) {
        return Stream.concat(
                        Stream.of(controller),
                        playerControl.entrySet().stream()
                                .filter(control -> control.getValue().equals(controller))
                                .map(Map.Entry::getKey))
                .distinct()
                .toList();
    }

    /**
     * Returns whose turn was the last one that was not an extra turn, after which the turn order goes on.
     *
     * @return the player, or empty if no turn began yet that the state knows about
     */
    @Rule("500.7")
    public Optional<PlayerId> regularTurn() {
        return regularTurn.stream().findFirst();
    }

    /**
     * Remembers whose turn was the last one that was not an extra turn.
     *
     * @param player the player
     */
    @Rule("500.7")
    public void setRegularTurn(PlayerId player) {
        regularTurn.clear();
        regularTurn.add(player);
    }

    /**
     * Returns who controls the spell or ability that is resolving.
     *
     * @return the player, or empty if nothing is resolving
     */
    @Rule("608.1")
    public Optional<PlayerId> cause() {
        return cause;
    }

    /**
     * Changes who controls the spell or ability that is resolving.
     *
     * @param newCause the player, or empty if nothing is resolving
     */
    @Rule("608.1")
    public void setCause(Optional<PlayerId> newCause) {
        cause = newCause;
    }

    /**
     * Lays down coins that were flipped for an effect, until the effect has its results.
     *
     * @param coins the coins
     */
    @Rule({"614.6", "705.1"})
    public void toss(List<Toss> coins) {
        tossed.addAll(coins);
    }

    /**
     * Returns how many coins lie there, so that an effect can take the ones that are added after this.
     *
     * @return the number of coins
     */
    public int tossedCount() {
        return tossed.size();
    }

    /**
     * Takes away the coins that were laid down after the first ones.
     *
     * @param first how many coins stay
     * @return the coins that were taken
     */
    @Rule("705.1")
    public List<Toss> takeTossedAfter(int first) {
        var added = tossed.subList(Math.min(first, tossed.size()), tossed.size());
        var taken = List.copyOf(added);
        added.clear();
        return taken;
    }

    /**
     * Remembers the current state.
     *
     * @return what is needed to return to it
     */
    @Rule("734.1")
    public Snapshot snapshot() {
        var restores = new ArrayList<Snapshot>();
        restores.add(saved(players));
        restores.add(saved(objects));
        restores.add(saved(lastKnown));
        restores.add(saved(controllers));
        restores.add(saved(activations));
        zones.values().forEach(zone -> restores.add(saved(zone)));
        restores.add(saved(effects));
        restores.add(saved(rules));
        restores.add(saved(delayed));
        restores.add(saved(pending));
        restores.add(saved(history));
        restores.add(saved(steady));
        restores.add(saved(skips));
        restores.add(saved(showings));
        restores.add(saved(exiledWith));
        restores.add(saved(extraTurns));
        restores.add(saved(tossed));
        restores.add(saved(regularTurn));
        restores.add(saved(handsAsTurnBegan));
        restores.add(saved(comingPlayerControl));
        restores.add(saved(playerControl));
        var oldCause = cause;
        var oldFirstStrikers = firstStrikers;
        var oldDamageSteps = damageSteps;
        var oldPriority = priority;
        var oldPasses = passes;
        var oldTurn = turn;
        var oldObject = lastObject;
        var oldTimestamp = lastTimestamp;
        var oldRandomUses = randomUses;
        var oldCoinFlips = coinFlips;
        var oldVersion = version;
        return () -> {
            restores.forEach(Snapshot::restore);
            firstStrikers = oldFirstStrikers;
            cause = oldCause;
            damageSteps = oldDamageSteps;
            priority = oldPriority;
            passes = oldPasses;
            turn = oldTurn;
            lastObject = oldObject;
            lastTimestamp = oldTimestamp;
            randomUses = oldRandomUses;
            coinFlips = oldCoinFlips;
            version = oldVersion;
        };
    }

    private static <K, V> Snapshot saved(Map<K, V> map) {
        var copy = new LinkedHashMap<>(map);
        return () -> {
            map.clear();
            map.putAll(copy);
        };
    }

    private static <T> Snapshot saved(Collection<T> collection) {
        var copy = new ArrayList<>(collection);
        return () -> {
            collection.clear();
            collection.addAll(copy);
        };
    }

    /** A step or phase that a player skips: the next one, or each one during the turn with a number. */
    @Rule({"614.10", "614.10a"})
    private record Skip(PlayerId player, TurnPeriod part, Optional<Integer> turn) {
        boolean isAbout(TurnPart beginning, boolean isPhase) {
            return switch (part) {
                case TurnPeriod.Step step -> step.step() == beginning;
                case TurnPeriod.Phase phase -> isPhase && phase.phase() == beginning.phase();
                case TurnPeriod.MainPhase _ ->
                    beginning == TurnPart.PRECOMBAT_MAIN || beginning == TurnPart.POSTCOMBAT_MAIN;
            };
        }
    }

    /** A state to return to. */
    @FunctionalInterface
    public interface Snapshot {
        /** Returns to the state as it was when the snapshot was made. */
        void restore();
    }
}
