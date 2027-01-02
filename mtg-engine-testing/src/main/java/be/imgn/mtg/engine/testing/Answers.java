package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The answers that a test prepares for the decisions of the players. Passing, not attacking, not blocking and
 * activating no mana ability need no answer, because they mean that the player does nothing. The parts of a cost are
 * paid in the order of the card unless a test says otherwise. Every other decision needs an answer.
 */
public final class Answers {
    private static final Set<Question> CONFIRMATIONS = Set.of(Question.MAY, Question.PAY, Question.ASSIGN_AS_UNBLOCKED);

    private Answers() {}

    /**
     * Chooses the targets for one use of the word "target". A player is a target by name, as in "Bob".
     *
     * @param names the targets
     * @return the answer
     */
    public static Answer targeting(String... names) {
        return options("targeting", Set.of(Question.TARGETS), names);
    }

    /**
     * Chooses a player as the target.
     *
     * @param player the target
     * @return the answer
     */
    public static Answer targeting(Player player) {
        return targeting(player.toString());
    }

    /**
     * Activates mana abilities, one by one, to pay a cost. For an object with several, "Adarkar Wastes: 2" is the
     * second activated ability.
     *
     * @param names the objects to use, as in "3 Forest"
     * @return the answer
     */
    public static Answer paying(String... names) {
        return options("paying", Set.of(Question.MANA_ABILITY), names);
    }

    /**
     * Chooses which mana to spend.
     *
     * @param mana the mana, as in "{G}{G}"
     * @return the answer
     */
    public static Answer spending(String mana) {
        return options("spending", Set.of(Question.MANA), mana);
    }

    /**
     * Chooses which type of mana to add.
     *
     * @param type the type, as in "green"
     * @return the answer
     */
    public static Answer producing(String type) {
        return options("producing", Set.of(Question.MANA_TYPE), type);
    }

    /**
     * Chooses what to sacrifice.
     *
     * @param names what to sacrifice
     * @return the answer
     */
    public static Answer sacrificing(String... names) {
        return options("sacrificing", Set.of(Question.SACRIFICE), names);
    }

    /**
     * Chooses what to discard.
     *
     * @param names what to discard
     * @return the answer
     */
    public static Answer discarding(String... names) {
        return options("discarding", Set.of(Question.DISCARD), names);
    }

    /**
     * Chooses what to tap to pay a cost.
     *
     * @param names what to tap
     * @return the answer
     */
    public static Answer tapping(String... names) {
        return options("tapping", Set.of(Question.TAP), names);
    }

    /**
     * Finds cards in a library.
     *
     * @param names the cards, or nothing
     * @return the answer
     */
    public static Answer finding(String... names) {
        return options("finding", Set.of(Question.SEARCH), names);
    }

    /**
     * Chooses what an Aura that was not cast enchants.
     *
     * @param name what to enchant
     * @return the answer
     */
    public static Answer enchanting(String name) {
        return options("enchanting", Set.of(Question.ENCHANT), name);
    }

    /**
     * Chooses which legendary permanent to keep.
     *
     * @param name the permanent
     * @return the answer
     */
    public static Answer keeping(String name) {
        return options("keeping", Set.of(Question.LEGEND), name);
    }

    /**
     * Chooses modes.
     *
     * @param numbers the modes, from 1
     * @return the answer
     */
    public static Answer modes(int... numbers) {
        return options(
                "modes",
                Set.of(Question.MODES),
                Arrays.stream(numbers).mapToObj(Integer::toString).toArray(String[]::new));
    }

    /**
     * Chooses anything else that is asked for: objects, a color, a creature type, another word, one of several costs,
     * what to remove counters from and which kind, a player by name, as in "Bob", or a step or phase by the words of
     * the card, as in "draw step", "main phase" and "combat phase". Options without a name have a number, from 1.
     *
     * @param names what to choose
     * @return the answer
     */
    public static Answer choosing(String... names) {
        return options(
                "choosing",
                Set.of(
                        Question.OBJECTS,
                        Question.COLOR,
                        Question.CREATURE_TYPE,
                        Question.WORD,
                        Question.SOURCE,
                        Question.OPTION,
                        Question.COST,
                        Question.REMOVE_COUNTERS,
                        Question.COUNTER_KIND,
                        Question.TRIGGER_EVENT,
                        Question.REPLACEMENT,
                        Question.STEP_OR_PHASE,
                        Question.PLAYER),
                names);
    }

    /**
     * Chooses a player, when an effect lets a player choose one.
     *
     * @param player the chosen player
     * @return the answer
     */
    public static Answer choosing(Player player) {
        return choosing(player.toString());
    }

    /**
     * Calls a side of a coin before it is flipped. The player wins the flip if the coin shows that side: see
     * {@link Scenario#coins}.
     *
     * @param side the side: "heads" or "tails"
     * @return the answer
     */
    public static Answer calling(String side) {
        return options("calling", Set.of(Question.COIN_CALL), side);
    }

    /**
     * Chooses which of the coins that a player flipped have no result. A coin is the side that it shows, "heads" or
     * "tails". If the player called the flips and that does not say which coin it is, it is "heads, won" or "tails,
     * lost".
     *
     * @param coins the coins to ignore, as in "tails" or "2 heads"
     * @return the answer
     */
    public static Answer ignoring(String... coins) {
        return options("ignoring", Set.of(Question.IGNORED_COINS), coins);
    }

    /**
     * Stops doing what an effect repeats until the player chooses to stop.
     *
     * @return the answer
     */
    public static Answer stopping() {
        return new Answer(Set.of(Question.STOP), new Answer.Reply.Confirmation(true), "stopping()");
    }

    /**
     * Goes on doing what an effect repeats until the player chooses to stop.
     *
     * @return the answer
     */
    public static Answer continuing() {
        return new Answer(Set.of(Question.STOP), new Answer.Reply.Confirmation(false), "continuing()");
    }

    /**
     * Guesses whether what an effect asks about is true, as in "guesses whether a card with that name is in your hand".
     *
     * @param isTrue what the player guesses: that it is true, or that it is not
     * @return the answer
     */
    public static Answer guessing(boolean isTrue) {
        return new Answer(Set.of(Question.GUESS), new Answer.Reply.Confirmation(isTrue), "guessing(" + isTrue + ")");
    }

    /**
     * Puts things in order: costs to pay, abilities on the stack, or objects that move together.
     *
     * @param names the things, from the first to the last
     * @return the answer
     */
    public static Answer ordering(String... names) {
        return options(
                "ordering",
                Set.of(Question.COST_ORDER, Question.TRIGGER_ORDER, Question.OBJECT_ORDER, Question.DAMAGE_ORDER),
                names);
    }

    /**
     * Chooses the name of a card.
     *
     * @param name the name
     * @return the answer
     */
    public static Answer naming(String name) {
        return new Answer(Set.of(), new Answer.Reply.CardName(name), "naming(" + name + ")");
    }

    /**
     * Chooses a value of X.
     *
     * @param number the value
     * @return the answer
     */
    public static Answer x(int number) {
        return new Answer(Set.of(Question.X), new Answer.Reply.Amount(number), "x(" + number + ")");
    }

    /**
     * Attacks the only opponent.
     *
     * @param names the attackers
     * @return the answer
     */
    public static Answer attacking(String... names) {
        return attacking(Optional.empty(), List.of(names));
    }

    /**
     * Attacks a player.
     *
     * @param player the player to attack
     * @param names the attackers
     * @return the answer
     */
    public static Answer attacking(Player player, String... names) {
        return attacking(Optional.of(player), List.of(names));
    }

    private static Answer attacking(Optional<Player> player, List<String> names) {
        return new Answer(
                Set.of(), new Answer.Reply.Attack(Reference.parseAll(names), player), "attacking(" + names + ")");
    }

    /**
     * Blocks with a creature.
     *
     * @param blocker the blocking creature
     * @param attackers the attackers that it blocks
     * @return the answer
     */
    public static Answer blocking(String blocker, String... attackers) {
        return new Answer(
                Set.of(),
                new Answer.Reply.Block(Reference.parse(blocker), Reference.parseAll(List.of(attackers))),
                "blocking(" + blocker + ")");
    }

    /**
     * Divides the combat damage of a creature.
     *
     * @param creature the creature
     * @param portions the damage for each recipient
     * @return the answer
     */
    public static Answer assigning(String creature, Portion... portions) {
        return new Answer(
                Set.of(),
                new Answer.Reply.Assignment(Reference.parse(creature), List.of(portions)),
                "assigning(" + creature + ", " + List.of(portions) + ")");
    }

    /**
     * Divides something among targets.
     *
     * @param portions how much each target gets
     * @return the answer
     */
    public static Answer dividing(Portion... portions) {
        return new Answer(
                Set.of(), new Answer.Reply.Division(List.of(portions)), "dividing(" + List.of(portions) + ")");
    }

    /**
     * Describes a part of something that is divided.
     *
     * @param recipient who or what gets it
     * @param amount how much
     * @return the portion
     */
    public static Portion to(String recipient, int amount) {
        return new Portion(Reference.parse(recipient), amount);
    }

    /**
     * Does something that is optional, including paying a cost.
     *
     * @return the answer
     */
    public static Answer accepting() {
        return new Answer(CONFIRMATIONS, new Answer.Reply.Confirmation(true), "accepting()");
    }

    /**
     * Doesn't do something that is optional.
     *
     * @return the answer
     */
    public static Answer declining() {
        return new Answer(CONFIRMATIONS, new Answer.Reply.Confirmation(false), "declining()");
    }

    /**
     * Limits an answer to the decisions that one player makes, for when several players decide the same thing. A player
     * who controls another player makes the decisions of both, and a player who is controlled makes none.
     *
     * @param player the player
     * @param answer the answer
     * @return the answer of that player
     */
    public static Answer by(Player player, Answer answer) {
        return answer.by(player);
    }

    /**
     * Limits an answer to the decisions that a player makes for another player, whom they control during this turn.
     *
     * @param controller who decides
     * @param controlled the player whose decision it is
     * @param answer the answer
     * @return the answer of the controller for that player
     */
    @Rule("724.5")
    public static Answer by(Player controller, Player controlled, Answer answer) {
        return answer.by(controller, controlled);
    }

    private static Answer options(String description, Set<Question> questions, String... names) {
        return new Answer(
                questions,
                new Answer.Reply.Options(Reference.parseAll(List.of(names))),
                description + "(" + String.join(", ", names) + ")");
    }
}
