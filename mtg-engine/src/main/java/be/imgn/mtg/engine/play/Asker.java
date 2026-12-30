package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.card.Named;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Asks players for decisions and checks the answers. It does not ask when only one answer is possible. */
@GameScoped
final class Asker {
    private final Decisions decisions;
    private final Table table;

    @Inject
    Asker(Decisions decisions, Table table) {
        this.decisions = decisions;
        this.table = table;
    }

    <T> List<T> choose(PlayerId player, Question question, int minimum, int maximum, List<T> options) {
        if (options.size() < minimum) {
            throw new IllegalActionException(
                    "%s cannot choose %d for %s among %s".formatted(player, minimum, question, options));
        }
        if (minimum == options.size()) {
            decisions.noChoice(new Choice<>(present(player), question, minimum, maximum, options, table.current()));
            return options;
        }
        return maximum == 0 ? List.of() : answer(player, question, minimum, maximum, options);
    }

    <T> T chooseOne(PlayerId player, Question question, List<T> options) {
        return choose(player, question, 1, 1, options).getFirst();
    }

    <T> List<T> order(PlayerId player, Question question, List<T> options) {
        return options.size() < 2 ? options : answer(player, question, options.size(), options.size(), options);
    }

    boolean confirm(PlayerId player, Question question) {
        return decisions.confirm(present(player), question, table.current());
    }

    int number(PlayerId player, Question question) {
        var number = decisions.number(present(player), question, table.current());
        if (number < 0) {
            throw new IllegalActionException("%s cannot choose %d for %s".formatted(player, number, question));
        }
        return number;
    }

    @Rule("201.4")
    Named name(PlayerId player) {
        return decisions.name(present(player), table.current());
    }

    /** Lets a player divide something among targets, which must each get at least 1. */
    @Rule("601.2d")
    Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among) {
        if (among.isEmpty()) {
            return Map.of();
        }
        if (among.size() == 1) {
            return Map.of(among.getFirst(), total);
        }
        var division = decisions.divide(present(player), total, among, table.current());
        var sum = division.values().stream().mapToInt(Integer::intValue).sum();
        if (!division.keySet().equals(Set.copyOf(among))
                || sum != total
                || division.values().stream().anyMatch(portion -> portion < 1)) {
            throw new IllegalActionException("%s cannot divide %d as %s".formatted(player, total, division));
        }
        return division;
    }

    /** Returns who chooses if a player who should do so has left the game. */
    @Rule("800.4h")
    private PlayerId present(PlayerId player) {
        return table.current().state().playersFrom(player).getFirst();
    }

    private <T> List<T> answer(PlayerId player, Question question, int minimum, int maximum, List<T> options) {
        var chosen = List.copyOf(
                decisions.choose(new Choice<>(present(player), question, minimum, maximum, options, table.current())));
        var left = new ArrayList<>(options);
        for (var option : chosen) {
            if (!left.remove(option)) {
                throw new IllegalActionException(
                        "%s cannot choose %s for %s, only %s".formatted(player, option, question, options));
            }
        }
        if (chosen.size() < minimum || chosen.size() > maximum) {
            throw new IllegalActionException("%s must choose from %d to %d for %s, not %d"
                    .formatted(player, minimum, maximum, question, chosen.size()));
        }
        return chosen;
    }
}
