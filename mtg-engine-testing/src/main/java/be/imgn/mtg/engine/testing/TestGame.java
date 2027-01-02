package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * A game that a test plays. Everything that players do goes through the engine, with the decisions that the test
 * prepares for it. An illegal action, a decision without an answer and an answer without a decision all fail.
 */
public final class TestGame {
    private static final int MOST_PASSES = 1000;

    private final Game game;
    private final Script script;
    private final Names names;

    TestGame(Game game, Script script, Names names) {
        this.game = game;
        this.script = script;
        this.names = names;
    }

    private Board board() {
        return game.board();
    }

    private List<ObjectView> objects(Predicate<ObjectView> filter) {
        return board().objects().stream().filter(filter).toList();
    }

    private List<ObjectView> permanents() {
        return objects(object -> object.object().isPermanent());
    }

    private List<ObjectView> in(Zone zone, Player owner) {
        return board().state().zone(zone, owner.id()).stream()
                .map(board()::known)
                .toList();
    }

    private ObjectView onBattlefield(Reference reference) {
        return names.find(reference, permanents(), "on the battlefield", board());
    }

    private void act(Player player, PlayerAction action, Answer... answers) {
        script.during(List.of(answers), () -> game.act(player.id(), action));
    }

    /**
     * Casts a spell, which stays on the stack.
     *
     * @param player who casts it
     * @param card the card, in the player's hand
     * @param answers what players decide while it is cast
     */
    @Rule("601.2")
    public void cast(Player player, String card, Answer... answers) {
        act(player, new PlayerAction.Cast(inHand(player, card)), answers);
    }

    /**
     * Plays a land.
     *
     * @param player who plays it
     * @param card the card, in the player's hand
     * @param answers what players decide while it enters
     */
    @Rule("116.2a")
    public void play(Player player, String card, Answer... answers) {
        act(player, new PlayerAction.PlayLand(inHand(player, card)), answers);
    }

    /**
     * Casts a spell from exile, which an effect allows. It stays on the stack.
     *
     * @param player who casts it
     * @param card the card in exile, face up or face down
     * @param answers what players decide while it is cast
     */
    @Rule({"406.3a", "601.2"})
    public void castFromExile(Player player, String card, Answer... answers) {
        act(player, new PlayerAction.Cast(inExile(card)), answers);
    }

    /**
     * Plays a land from exile, which an effect allows.
     *
     * @param player who plays it
     * @param card the card in exile, face up or face down
     * @param answers what players decide while it enters
     */
    @Rule({"116.2a", "406.3a"})
    public void playFromExile(Player player, String card, Answer... answers) {
        act(player, new PlayerAction.PlayLand(inExile(card)), answers);
    }

    private ObjectId inExile(String card) {
        var exiled = objects(object -> object.object().zone() == Zone.EXILE);
        return names.find(Reference.parse(card), exiled, "in exile", board()).id();
    }

    private ObjectId inHand(Player player, String card) {
        return names.find(Reference.parse(card), in(Zone.HAND, player), "in the hand of " + player, board())
                .id();
    }

    /**
     * Activates an ability.
     *
     * @param player who activates it
     * @param source the permanent or the card in the player's graveyard, or "Adarkar Wastes: 2" for its second
     *     activated ability if it has several
     * @param answers what players decide while it is activated
     * @throws AssertionError if it is not clear which ability to activate
     */
    @Rule("602.2")
    public void activate(Player player, String source, Answer... answers) {
        var reference = Reference.parse(source);
        var buried = in(Zone.GRAVEYARD, player).stream()
                .filter(card -> names.matches(reference, card, board()))
                .toList();
        var isOnBattlefield = permanents().stream().anyMatch(permanent -> names.matches(reference, permanent, board()));
        var object = buried.isEmpty() || isOnBattlefield
                ? onBattlefield(reference)
                : names.find(reference, buried, "in the graveyard of " + player, board());
        var abilities = Abilities.activated(object);
        if ((reference.ability() == 0 && abilities.size() != 1) || reference.ability() > abilities.size()) {
            throw new AssertionError("%s has %d activated abilities, which are numbered as in \"%s: 1\""
                    .formatted(reference, abilities.size(), reference.name()));
        }
        var ability = abilities.get(Math.max(reference.ability() - 1, 0));
        act(player, new PlayerAction.Activate(object.id(), ability), answers);
    }

    /**
     * Makes a player concede.
     *
     * @param player the player
     */
    @Rule("104.3a")
    public void concede(Player player) {
        act(player, new PlayerAction.Concede());
    }

    /**
     * Makes the player with priority pass, so that the next player gets it.
     *
     * @param answers what players decide because of that
     */
    @Rule("117.3d")
    public void pass(Answer... answers) {
        script.during(List.of(answers), this::passOnce);
    }

    private void passOnce() {
        game.act(game.priority().orElseThrow(() -> new AssertionError("The game is over")), new PlayerAction.Pass());
    }

    /**
     * Lets all players pass, so that the spell or ability on top of the stack resolves.
     *
     * @param answers what players decide while it resolves
     */
    @Rule("117.4")
    public void resolve(Answer... answers) {
        script.during(List.of(answers), this::resolveTop);
    }

    private void resolveTop() {
        if (stack().isEmpty()) {
            throw new AssertionError("The stack is empty");
        }
        do {
            passOnce();
        } while (board().state().passes() > 0 && game.outcome().isEmpty());
    }

    /**
     * Lets everything on the stack resolve, including what is added meanwhile.
     *
     * @param answers what players decide while it resolves
     */
    @Rule("117.4")
    public void resolveStack(Answer... answers) {
        script.during(List.of(answers), () -> {
            resolveTop();
            while (!stack().isEmpty() && game.outcome().isEmpty()) {
                resolveTop();
            }
        });
    }

    /**
     * Lets all players pass until the next time that a step begins, on anybody's turn.
     *
     * @param step the step
     * @param answers what players decide until then
     */
    public void advanceTo(Step step, Answer... answers) {
        advance(turn -> turn.part() == step.part(), List.of(answers));
    }

    /**
     * Lets all players pass until the next time that a step begins on the turn of a player.
     *
     * @param active whose turn it must be
     * @param step the step
     * @param answers what players decide until then
     */
    public void advanceTo(Player active, Step step, Answer... answers) {
        advance(turn -> turn.part() == step.part() && turn.activePlayer().equals(active.id()), List.of(answers));
    }

    private void advance(Predicate<Turn> isThere, List<Answer> answers) {
        script.during(answers, () -> {
            var start = board().state().turn();
            for (var passes = 0; passes < MOST_PASSES; passes++) {
                passOnce();
                var turn = board().state().turn();
                if (game.outcome().isPresent()) {
                    throw new AssertionError("The game ended before that step");
                }
                if (!turn.equals(start) && isThere.test(turn)) {
                    return;
                }
            }
            throw new AssertionError("The step never comes");
        });
    }

    /**
     * Checks that the rules forbid something. The game returns to what it was before the action, also when the action
     * is several steps of which the last one is forbidden, as in {@code advanceTo} with an illegal attack.
     *
     * @param reason a part of the message that says why, so that it does not fail for another reason
     * @param action what a player tries, through this game
     * @throws AssertionError if it is legal, or illegal for another reason
     */
    @Rule("734.1")
    public void assertIllegal(String reason, Runnable action) {
        var before = board().state().version();
        var snapshot = board().state().snapshot();
        try {
            action.run();
        } catch (IllegalActionException | NotPossibleError e) {
            snapshot.restore();
            if (!e.toString().contains(reason)) {
                throw new AssertionError("It is illegal, but for another reason than \"%s\"".formatted(reason), e);
            }
            return;
        }
        throw new AssertionError("It is legal: the game changed from version %d to %d"
                .formatted(before, board().state().version()));
    }

    /**
     * Returns a permanent as it is now.
     *
     * @param name the permanent
     * @return what the game shows about it
     */
    public GameCard permanent(String name) {
        return new GameCard(onBattlefield(Reference.parse(name)), board(), names);
    }

    /**
     * Returns a spell or ability on the stack as it is now.
     *
     * @param name the spell, or "ability of" its source
     * @return what the game shows about it
     */
    public GameCard onStack(String name) {
        var stack = objects(object -> object.object().zone() == Zone.STACK);
        return new GameCard(names.find(Reference.parse(name), stack, "on the stack", board()), board(), names);
    }

    /**
     * Returns the names of the permanents that a player controls.
     *
     * @param player the player
     * @return the names, in the order in which the permanents entered
     */
    public List<String> battlefield(Player player) {
        return names.describeAll(
                permanents().stream()
                        .filter(object -> object.controller().equals(player.id()))
                        .toList(),
                board());
    }

    /**
     * Returns the names of the cards in a hand.
     *
     * @param player the player
     * @return the names, in the order in which the cards got there
     */
    public List<String> hand(Player player) {
        return names.describeAll(in(Zone.HAND, player), board());
    }

    /**
     * Returns the names of the cards in a graveyard.
     *
     * @param player the player
     * @return the names, from the first card to the top one
     */
    public List<String> graveyard(Player player) {
        return names.describeAll(in(Zone.GRAVEYARD, player), board());
    }

    /**
     * Returns the names of the cards in a library.
     *
     * @param player the player
     * @return the names, from the top
     */
    public List<String> library(Player player) {
        return names.describeAll(in(Zone.LIBRARY, player), board());
    }

    /**
     * Returns the names of a player's cards in exile.
     *
     * @param player the player
     * @return the names, in the order in which the cards got there
     */
    public List<String> exile(Player player) {
        return names.describeAll(in(Zone.EXILE, player), board());
    }

    /**
     * Returns the names of the spells and abilities on the stack.
     *
     * @return the names, from the top
     */
    public List<String> stack() {
        return names.describeAll(
                board().state().zone(Zone.STACK).stream()
                        .map(board()::known)
                        .toList()
                        .reversed(),
                board());
    }

    /**
     * Returns a life total.
     *
     * @param player the player
     * @return the life total
     */
    public int life(Player player) {
        return board().state().player(player.id()).life();
    }

    /**
     * Returns the mana in a mana pool.
     *
     * @param player the player
     * @return the mana, as in "{G}{G}"
     */
    public String mana(Player player) {
        return Labels.mana(board().state().player(player.id()).mana());
    }

    /**
     * Returns whether a player can see a card.
     *
     * @param viewer who looks
     * @param owner in whose hand the card is
     * @param card the card
     * @return whether the player can see it
     */
    @Rule("400.2")
    public boolean canSee(Player viewer, Player owner, String card) {
        return game.canSee(viewer.id(), inHand(owner, card));
    }

    /**
     * Returns whether a player can see a card in exile.
     *
     * @param viewer who looks
     * @param card the card in exile, face up or face down
     * @return whether the player can see it
     */
    @Rule({"400.2", "406.3"})
    public boolean canSeeInExile(Player viewer, String card) {
        return game.canSee(viewer.id(), inExile(card));
    }

    /**
     * Returns whose turn it is.
     *
     * @return the active player
     */
    public Player activePlayer() {
        return Player.of(board().state().turn().activePlayer());
    }

    /**
     * Returns who makes the choices and decisions of a player now: the player who controls them during this turn, or
     * else the player.
     *
     * @param player the player
     * @return who decides for that player
     */
    @Rule("724.5")
    public Player decider(Player player) {
        return Player.of(game.decider(player.id()));
    }

    /**
     * Returns who won.
     *
     * @return the winner, or empty if the game goes on or is a draw
     */
    public Optional<Player> winner() {
        return game.outcome()
                .flatMap(outcome ->
                        outcome instanceof Outcome.Won won ? Optional.of(Player.of(won.player())) : Optional.empty());
    }

    /**
     * Returns everything that happened since the test began.
     *
     * @return a sentence for each event, such as "Bob draws a card"
     */
    public List<String> events() {
        var sentences = new Sentences(names, board());
        return board().state().history().stream()
                .map(past -> sentences.describe(past.event()))
                .toList();
    }

    /** Returns how many coins were flipped. */
    int flips() {
        return board().state().coinFlips();
    }

    /** Describes the whole game, for when a test fails. */
    String describe() {
        var text = new StringBuilder();
        var state = board().state();
        text.append("Turn %d of %s, %s; priority: %s%n"
                .formatted(
                        state.turn().number(),
                        activePlayer(),
                        Labels.word(state.turn().part()),
                        game.priority()
                                .map(player -> Player.of(player).toString())
                                .orElse("nobody")));
        for (var id : state.players()) {
            var player = Player.of(id);
            text.append("%s: %d life %s%n".formatted(player, life(player), mana(player)));
            if (decider(player) != player) {
                text.append("  controlled by %s%n".formatted(decider(player)));
            }
            text.append("  hand %s, library %d, graveyard %s, exile %s%n"
                    .formatted(hand(player), library(player).size(), graveyard(player), exile(player)));
            permanents().stream()
                    .filter(object -> object.controller().equals(id))
                    .forEach(object -> text.append("  %s%n".formatted(new GameCard(object, board(), names))));
        }
        text.append("Stack %s%n".formatted(stack()));
        text.append("What happened:%n".formatted());
        events().forEach(event -> text.append("  %s%n".formatted(event)));
        return text.toString();
    }
}
