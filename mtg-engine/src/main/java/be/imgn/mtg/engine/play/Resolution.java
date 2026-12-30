package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Choices;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The instructions of a spell or ability while they are followed. */
public final class Resolution {
    private final Resolver resolver;
    private Frame frame;
    private final Map<ObjectId, ObjectId> moved = new LinkedHashMap<>();

    Resolution(Resolver resolver, Frame frame, Map<ObjectId, ObjectId> moved) {
        this.resolver = resolver;
        this.frame = frame;
        this.moved.putAll(moved);
        this.moved.putAll(Happened.moves(frame.event().stream().toList()));
    }

    Resolver resolver() {
        return resolver;
    }

    Frame frame() {
        return frame;
    }

    GameState state() {
        return resolver.state();
    }

    /** Returns what the words of the effect refer to now. */
    @Rule("608.2h")
    Context context() {
        Choices choices = (chooser, minimum, maximum, among) ->
                resolver.asker().choose(chooser, Question.OBJECTS, minimum, maximum, among);
        return new Context(resolver.queries(), resolver.table().current(), frame, choices);
    }

    int count(Amount amount) {
        return Math.max(0, resolver.queries().count(amount, context()));
    }

    /** Returns players in the order in which they make choices. */
    @Rule({"101.4", "608.2e"})
    List<PlayerId> players(Selection.OfPlayers players) {
        var chosen = resolver.queries().players(players, context());
        return state().playersFromActive().stream().filter(chosen::contains).toList();
    }

    /** Returns the selected objects that still exist, or that this spell or ability can find in their new zone. */
    @Rule({"400.7e", "400.7j", "608.2b"})
    List<ObjectView> objects(Selection.OfObjects objects) {
        return resolver.queries().subjects(objects, context()).stream()
                .flatMap(subject -> subject instanceof ObjectId id ? find(id).stream() : Stream.empty())
                .distinct()
                .toList();
    }

    private Optional<ObjectView> find(ObjectId id) {
        var found = id;
        while (moved.containsKey(found)) {
            found = moved.get(found);
        }
        return resolver.table().current().current(found);
    }

    /** Returns the words of this effect for something that happens later, about the objects as they are now. */
    @Rule({"400.7j", "603.7c"})
    Frame lasting() {
        return new Frame(
                find(frame.source()).map(ObjectView::id).orElse(frame.source()),
                frame.you(),
                frame.targets().stream()
                        .map(targets -> targets.stream()
                                .map(target -> target instanceof ObjectId id
                                        ? find(id).map(ObjectView::id).orElse(id)
                                        : target)
                                .toList())
                        .toList(),
                frame.event(),
                frame.x(),
                frame.memory());
    }

    void perform(List<? extends Action> actions) {
        moved.putAll(resolver.performer().perform(actions).moved());
    }

    void follow(List<Effect> effects) {
        effects.forEach(effect -> resolver.perform(effect, this));
    }

    void found(Map<ObjectId, ObjectId> objects) {
        moved.putAll(objects);
    }

    Memory memory() {
        return frame.memory();
    }

    /** Changes what later words of this spell or ability refer to. */
    @Rule("608.2c")
    void remember(Memory memory) {
        frame = frame.with(memory);
    }
}
