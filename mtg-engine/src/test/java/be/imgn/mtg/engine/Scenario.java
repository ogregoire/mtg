package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;

import be.imgn.inject.Injector;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.GameFactory;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Chance;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** A game in the first main phase, with decisions that a test prepares. Anything else gets a simple answer. */
final class Scenario implements Decisions {
    static final PlayerId ALICE = new PlayerId(0);
    static final PlayerId BOB = new PlayerId(1);
    static final PlayerId CAROL = new PlayerId(2);
    private static final GameFactory GAMES = Injector.create().getInstance(GameFactory.class);
    private static final int LIBRARY = 20;

    private final GameState state;
    private final Map<Question, Function<Choice<?>, List<?>>> answers = new EnumMap<>(Question.class);
    private final Set<Question> confirmed = new LinkedHashSet<>();
    private final Map<ObjectId, Subject> attacks = new LinkedHashMap<>();
    private final Map<ObjectId, List<ObjectId>> blocks = new LinkedHashMap<>();
    private final Map<ObjectId, Map<Subject, Integer>> damage = new LinkedHashMap<>();
    private final List<Question> asked = new ArrayList<>();
    private int number;
    private Named name = new Named("Plains");
    private Optional<Game> game = Optional.empty();

    Scenario() {
        this(List.of(ALICE, BOB));
    }

    Scenario(List<PlayerId> players) {
        this(players, Chance.seeded(1));
    }

    Scenario(List<PlayerId> players, Chance chance) {
        state = new GameState(players, chance);
        state.setTurn(new Turn(3, ALICE, TurnPart.PRECOMBAT_MAIN));
        for (var player : players) {
            for (var i = 0; i < LIBRARY; i++) {
                state.create(basicLand(LandType.PLAINS), player, player, Zone.LIBRARY);
            }
        }
    }

    GameState state() {
        return state;
    }

    ObjectId put(Zone zone, PlayerId player, Nature nature) {
        return state.create(nature, player, player, zone).id();
    }

    /** Puts a permanent on the battlefield, which its controller has controlled since before this turn. */
    ObjectId permanent(PlayerId player, Nature nature) {
        var id = put(Zone.BATTLEFIELD, player, nature);
        state.beganTurnWith(List.of(id));
        return id;
    }

    ObjectId hand(PlayerId player, Nature nature) {
        return put(Zone.HAND, player, nature);
    }

    Game game() {
        if (game.isEmpty()) {
            game = Optional.of(GAMES.resume(state, this));
        }
        return game.get();
    }

    static Game start(List<List<CardDefinition>> decks, long seed, Decisions decisions) {
        return GAMES.start(decks, seed, decisions);
    }

    void answer(Question question, Object... options) {
        answers.put(question, _ -> List.of(options));
    }

    void answer(Question question, Function<Choice<?>, List<?>> answer) {
        answers.put(question, answer);
    }

    void agree(Question question) {
        confirmed.add(question);
    }

    void setNumber(int newNumber) {
        number = newNumber;
    }

    void attack(ObjectId attacker, Subject attacked) {
        attacks.put(attacker, attacked);
    }

    void block(ObjectId blocker, ObjectId... attackers) {
        blocks.put(blocker, List.of(attackers));
    }

    void assign(ObjectId creature, Map<Subject, Integer> assigned) {
        damage.put(creature, assigned);
    }

    List<Question> asked() {
        return asked;
    }

    PlayerId active() {
        return game().priority().orElseThrow();
    }

    void cast(PlayerId player, ObjectId card) {
        game().act(player, new PlayerAction.Cast(card));
    }

    void play(PlayerId player, ObjectId card) {
        game().act(player, new PlayerAction.PlayLand(card));
    }

    void activate(PlayerId player, ObjectId object, Ability.Activated ability) {
        game().act(player, new PlayerAction.Activate(object, ability));
    }

    /** Lets all players pass, which resolves the top of the stack or ends the step. */
    void passAll() {
        var players = state.players().size();
        for (var i = 0; i < players && game().outcome().isEmpty(); i++) {
            game().act(active(), new PlayerAction.Pass());
        }
    }

    void resolve(PlayerId player, ObjectId card) {
        cast(player, card);
        resolveStack();
    }

    void resolveStack() {
        while (!state.zone(Zone.STACK).isEmpty() && game().outcome().isEmpty()) {
            passAll();
        }
    }

    void passUntil(TurnPart part) {
        var start = state.turn();
        do {
            game().act(active(), new PlayerAction.Pass());
        } while (game().outcome().isEmpty()
                && (state.turn().equals(start) || state.turn().part() != part));
    }

    Optional<ObjectView> find(ObjectId id) {
        return game().board().current(id);
    }

    boolean isOnBattlefield(ObjectId id) {
        return find(id).filter(object -> object.object().isPermanent()).isPresent();
    }

    int life(PlayerId player) {
        return state.player(player).life();
    }

    int size(Zone zone, PlayerId player) {
        return state.zone(zone, player).size();
    }

    List<ObjectView> battlefield(PlayerId player) {
        return game().board().objects().stream()
                .filter(object ->
                        object.object().isPermanent() && object.controller().equals(player))
                .toList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> List<T> choose(Choice<T> choice) {
        asked.add(choice.question());
        var answer = answers.get(choice.question());
        if (answer != null) {
            return (List<T>) answer.apply(choice);
        }
        var count = choice.question() == Question.MANA_ABILITY ? 1 : choice.minimum();
        return choice.options().subList(0, Math.min(count, choice.options().size()));
    }

    @Override
    public boolean confirm(PlayerId player, Question question, Board board) {
        asked.add(question);
        return confirmed.contains(question);
    }

    @Override
    public int number(PlayerId player, Question question, Board board) {
        return number;
    }

    @Override
    public Map<ObjectId, Subject> attackers(PlayerId player, Map<ObjectId, List<Subject>> options, Board board) {
        return attacks;
    }

    @Override
    public Map<ObjectId, List<ObjectId>> blockers(PlayerId player, Map<ObjectId, List<ObjectId>> options, Board board) {
        var own = new LinkedHashMap<>(blocks);
        own.keySet().removeIf(blocker -> !board.known(blocker).controller().equals(player));
        return own;
    }

    @Override
    public Map<Subject, Integer> assignDamage(
            PlayerId player, ObjectView creature, int amount, List<Subject> recipients, Board board) {
        return damage.getOrDefault(creature.id(), Map.of(recipients.getFirst(), amount));
    }

    void name(Named newName) {
        name = newName;
    }

    @Override
    public Named name(PlayerId player, Board board) {
        return name;
    }

    /** Gives everything but 1 to the first one. */
    @Override
    public Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among, Board board) {
        var division = new LinkedHashMap<Subject, Integer>();
        among.forEach(target -> division.put(target, 1));
        division.put(among.getFirst(), total - among.size() + 1);
        return division;
    }
}
