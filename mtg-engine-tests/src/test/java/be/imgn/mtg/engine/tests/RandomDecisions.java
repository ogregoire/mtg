package be.imgn.mtg.engine.tests;

import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.card.Named;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Decides everything at random, except that opening hands are kept and all possible mana is produced. */
record RandomDecisions(Random random) implements Decisions {
    private static final int LARGEST_NUMBER = 3;

    @Override
    public <T> List<T> choose(Choice<T> choice) {
        var options = new ArrayList<>(choice.options());
        Collections.shuffle(options, random);
        var most = Math.min(choice.maximum(), options.size());
        var count = choice.question() == Question.MANA_ABILITY
                ? most
                : choice.minimum() + random.nextInt(most - choice.minimum() + 1);
        return options.subList(0, count);
    }

    @Override
    public boolean confirm(PlayerId player, Question question, Board board) {
        return question != Question.MULLIGAN && random.nextBoolean();
    }

    @Override
    public int number(PlayerId player, Question question, Board board) {
        return random.nextInt(LARGEST_NUMBER + 1);
    }

    @Override
    public Map<ObjectId, Subject> attackers(PlayerId player, Map<ObjectId, List<Subject>> options, Board board) {
        return some(options);
    }

    @Override
    public Map<ObjectId, List<ObjectId>> blockers(PlayerId player, Map<ObjectId, List<ObjectId>> options, Board board) {
        var chosen = new LinkedHashMap<ObjectId, List<ObjectId>>();
        some(options).forEach((blocker, attacker) -> chosen.put(blocker, List.of(attacker)));
        return chosen;
    }

    private <T> Map<ObjectId, T> some(Map<ObjectId, List<T>> options) {
        var chosen = new LinkedHashMap<ObjectId, T>();
        options.forEach((creature, others) -> {
            if (random.nextBoolean()) {
                chosen.put(creature, others.get(random.nextInt(others.size())));
            }
        });
        return chosen;
    }

    @Override
    public Map<Subject, Integer> assignDamage(
            PlayerId player, ObjectView creature, int damage, List<Subject> recipients, Board board) {
        return Map.of(recipients.get(random.nextInt(recipients.size())), damage);
    }

    @Override
    public Named name(PlayerId player, Board board) {
        var names = board.objects().stream()
                .filter(object -> object.object().nature() instanceof Nature.Card)
                .flatMap(object -> object.characteristics().names().stream())
                .distinct()
                .toList();
        return names.get(random.nextInt(names.size()));
    }

    @Override
    public Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among, Board board) {
        var division = new LinkedHashMap<Subject, Integer>();
        among.forEach(target -> division.put(target, 1));
        for (var i = among.size(); i < total; i++) {
            division.merge(among.get(random.nextInt(among.size())), 1, Integer::sum);
        }
        return division;
    }
}
