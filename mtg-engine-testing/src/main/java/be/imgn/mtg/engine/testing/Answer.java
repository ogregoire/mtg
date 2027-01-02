package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What a player decides, prepared by a test. {@link Answers} creates them. */
public final class Answer {
    private final Optional<Player> player;
    private final Optional<Player> controlled;
    private final Set<Question> questions;
    private final Reply reply;
    private final String text;

    private Answer(
            Optional<Player> player, Optional<Player> controlled, Set<Question> questions, Reply reply, String text) {
        this.player = player;
        this.controlled = controlled;
        this.questions = questions;
        this.reply = reply;
        this.text = text;
    }

    Answer(Set<Question> questions, Reply reply, String text) {
        this(Optional.empty(), Optional.empty(), questions, reply, text);
    }

    Answer by(Player newPlayer) {
        return new Answer(Optional.of(newPlayer), Optional.empty(), questions, reply, text + " by " + newPlayer);
    }

    /** Limits this answer to what a player decides for a player whom they control. */
    @Rule("724.5")
    Answer by(Player controller, Player newControlled) {
        return new Answer(
                Optional.of(controller),
                Optional.of(newControlled),
                questions,
                reply,
                "%s by %s for %s".formatted(text, controller, newControlled));
    }

    /**
     * Returns whether this answers a question.
     *
     * @param decider who answers
     * @param asked whose decision it is, which is another player when the decider controls that player
     * @param question the question
     */
    boolean answers(PlayerId decider, PlayerId asked, Question question) {
        return questions.contains(question) && isFrom(decider, asked);
    }

    /** Returns whether this is an answer of a player, and if it says for whom, for that player. */
    @Rule("724.5")
    boolean isFrom(PlayerId decider, PlayerId asked) {
        return player.isEmpty()
                || (player.get().id().equals(decider)
                        && controlled.filter(other -> !other.id().equals(asked)).isEmpty());
    }

    Reply reply() {
        return reply;
    }

    /** Returns an answer for each mana ability, which are activated one by one, or this one. */
    List<Answer> parts() {
        return reply instanceof Reply.Options options && questions.contains(Question.MANA_ABILITY)
                ? options.options().stream()
                        .map(option -> new Answer(
                                player,
                                controlled,
                                questions,
                                new Reply.Options(List.of(option)),
                                "paying(" + option + ")"))
                        .toList()
                : List.of(this);
    }

    @Override
    public String toString() {
        return text;
    }

    /** What an answer says. */
    sealed interface Reply {
        /** Choose these options. */
        record Options(List<Reference> options) implements Reply {}

        /** Do something, or not. */
        record Confirmation(boolean agreed) implements Reply {}

        /** Choose a number. */
        record Amount(int number) implements Reply {}

        /** Choose the name of a card. */
        record CardName(String name) implements Reply {}

        /** Attack a player, or the only possible one. */
        record Attack(List<Reference> attackers, Optional<Player> attacked) implements Reply {}

        /** Block attackers. */
        record Block(Reference blocker, List<Reference> attackers) implements Reply {}

        /** Divide the combat damage of a creature. */
        record Assignment(Reference creature, List<Portion> portions) implements Reply {}

        /** Divide something among targets. */
        record Division(List<Portion> portions) implements Reply {}
    }
}
