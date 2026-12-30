package be.imgn.mtg.engine.testing;

import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.PlayerId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What a player decides, prepared by a test. {@link Answers} creates them. */
public final class Answer {
    private final Optional<Player> player;
    private final Set<Question> questions;
    private final Reply reply;
    private final String text;

    private Answer(Optional<Player> player, Set<Question> questions, Reply reply, String text) {
        this.player = player;
        this.questions = questions;
        this.reply = reply;
        this.text = text;
    }

    Answer(Set<Question> questions, Reply reply, String text) {
        this(Optional.empty(), questions, reply, text);
    }

    Answer by(Player newPlayer) {
        return new Answer(Optional.of(newPlayer), questions, reply, text + " by " + newPlayer);
    }

    boolean answers(PlayerId asked, Question question) {
        return questions.contains(question) && isFrom(asked);
    }

    boolean isFrom(PlayerId asked) {
        return player.isEmpty() || player.get().id().equals(asked);
    }

    Reply reply() {
        return reply;
    }

    /** Returns an answer for each mana ability, which are activated one by one, or this one. */
    List<Answer> parts() {
        return reply instanceof Reply.Options options && questions.contains(Question.MANA_ABILITY)
                ? options.options().stream()
                        .map(option -> new Answer(
                                player, questions, new Reply.Options(List.of(option)), "paying(" + option + ")"))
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
