package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.ChosenMode;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** Lets a player choose the modes and targets of a spell or ability on the stack. */
@GameScoped
final class Announcer {
    private final Table table;
    private final Queries queries;
    private final Targeting targeting;
    private final Asker asker;

    @Inject
    Announcer(Table table, Queries queries, Targeting targeting, Asker asker) {
        this.table = table;
        this.queries = queries;
        this.targeting = targeting;
        this.asker = asker;
    }

    /** Returns what the words of an object on the stack refer to. Inherited targets come before its own. */
    @Rule({"109.5", "113.7", "603.7c"})
    static Frame frame(ObjectView object, List<List<Subject>> targets) {
        var announcement = object.object().announcement();
        var all = new ArrayList<List<Subject>>();
        var source = object.id();
        if (object.object().nature() instanceof Nature.StackAbility ability) {
            source = ability.source();
            all.addAll(ability.inherited());
        }
        all.addAll(targets);
        return new Frame(
                source, object.controller(), all, announcement.event(), announcement.x(), announcement.memory());
    }

    /** Returns the chosen modes with their targets, or empty if there is no legal choice. */
    @Rule({"601.2b", "601.2c", "603.3c", "603.3d", "700.2a"})
    Optional<List<ChosenMode>> choose(ObjectId id) {
        var object = table.current().known(id);
        var text = StackText.of(object);
        var available = IntStream.range(0, text.modes().size())
                .filter(index -> isPossible(object, text.modes().get(index)))
                .boxed()
                .toList();
        var chosen = text.choice()
                .map(quantity -> chooseModes(object, quantity, available))
                .orElse(available.size() == text.modes().size() ? Optional.of(available) : Optional.empty());
        return chosen.map(modes -> modes.stream()
                .map(index ->
                        new ChosenMode(index, chooseTargets(object, text.modes().get(index))))
                .toList());
    }

    private Optional<List<Integer>> chooseModes(ObjectView object, Quantity quantity, List<Integer> available) {
        var context = queries.context(table.current(), frame(object, List.of()));
        var minimum = Quantities.minimum(quantity, context);
        var maximum = Math.min(available.size(), Quantities.maximum(quantity, context));
        if (available.isEmpty() || available.size() < minimum) {
            return Optional.empty();
        }
        return Optional.of(asker.choose(object.controller(), Question.MODES, minimum, maximum, available).stream()
                .sorted()
                .toList());
    }

    private boolean isPossible(ObjectView object, Instructions.Plain mode) {
        var frame = frame(object, List.of());
        var context = queries.context(table.current(), frame);
        return mode.targets().stream()
                .allMatch(spec -> targeting
                                .candidates(spec.kind(), frame, object.id(), table.current())
                                .size()
                        >= Quantities.minimum(spec.quantity(), context));
    }

    @Rule({"115.3", "601.2c"})
    private List<List<Subject>> chooseTargets(ObjectView object, Instructions.Plain mode) {
        var targets = new ArrayList<List<Subject>>();
        for (var spec : mode.targets()) {
            var frame = frame(object, targets);
            var context = queries.context(table.current(), frame);
            var candidates = targeting.candidates(spec.kind(), frame, object.id(), table.current());
            var maximum = Math.min(candidates.size(), Quantities.maximum(spec.quantity(), context));
            targets.add(asker.choose(
                    object.controller(),
                    Question.TARGETS,
                    Quantities.minimum(spec.quantity(), context),
                    maximum,
                    candidates));
        }
        return targets;
    }

    /** Returns the chosen modes with only the targets that are still legal. */
    @Rule("608.2b")
    List<ChosenMode> stillLegal(ObjectView object) {
        var modes = StackText.of(object).modes();
        return object.object().announcement().modes().stream()
                .map(chosen -> {
                    var specs = modes.get(chosen.index()).targets();
                    var frame = frame(object, chosen.targets());
                    return new ChosenMode(
                            chosen.index(),
                            IntStream.range(0, specs.size())
                                    .mapToObj(index -> {
                                        var legal = targeting.candidates(
                                                specs.get(index).kind(), frame, object.id(), table.current());
                                        return chosen.targets().get(index).stream()
                                                .filter(legal::contains)
                                                .toList();
                                    })
                                    .toList());
                })
                .toList();
    }
}
