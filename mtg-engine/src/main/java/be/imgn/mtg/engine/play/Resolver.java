package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.layer.Layers;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.ChosenMode;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.Zone;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Resolves what is on the stack. */
@GameScoped
final class Resolver {
    private final GameState state;
    private final Table table;
    private final Queries queries;
    private final Performer performer;
    private final Asker asker;
    private final Announcer announcer;
    private final Payments payments;
    private final Layers layers;
    private final Handlers<EffectHandler> handlers;

    @Inject
    Resolver(
            Table table,
            Performer performer,
            Asker asker,
            Announcer announcer,
            Payments payments,
            Layers layers,
            Map<String, EffectHandler> handlers) {
        this.state = table.state();
        this.table = table;
        this.queries = table.queries();
        this.performer = performer;
        this.asker = asker;
        this.announcer = announcer;
        this.payments = payments;
        this.layers = layers;
        this.handlers = new Handlers<>(handlers);
    }

    GameState state() {
        return state;
    }

    Table table() {
        return table;
    }

    Queries queries() {
        return queries;
    }

    Performer performer() {
        return performer;
    }

    Asker asker() {
        return asker;
    }

    Announcer announcer() {
        return announcer;
    }

    Payments payments() {
        return payments;
    }

    Layers layers() {
        return layers;
    }

    void perform(Effect effect, Resolution resolution) {
        handlers.of(effect).perform(effect, resolution);
    }

    /**
     * Follows instructions. The cards that they show are shown until all of them are followed.
     *
     * @return what the instructions refer to after they are followed
     */
    @Rule({"608.2c", "701.20a"})
    Frame follow(List<Effect> effects, Frame frame, Map<ObjectId, ObjectId> moved) {
        var before = state.cause();
        var shown = state.showings();
        state.setCause(Optional.of(frame.you()));
        var since = frame.memory().with(Memory.SINCE, Optional.of(state.historyLength()));
        var resolution = new Resolution(this, frame.with(since), moved);
        resolution.follow(effects);
        state.setCause(before);
        state.keepShowing(shown);
        return resolution.frame();
    }

    /** Resolves the topmost spell or ability. */
    @Rule({"608.1", "608.2a", "608.2b"})
    void resolveTop() {
        var object = table.current().known(state.zone(Zone.STACK).getLast());
        var modes = announcer.stillLegal(object);
        if (isConditionTrue(object) && hasLegalTarget(object, modes)) {
            if (StackText.isPermanentSpell(object)) {
                enter(object, modes);
            } else {
                var texts = StackText.of(object).modes();
                for (var mode : modes) {
                    var effects = texts.get(mode.index()).effects();
                    follow(
                            effects,
                            defined(effects, Announcer.frame(object, mode)),
                            object.object().announcement().moved());
                }
            }
        }
        leaveStack(object);
    }

    /** Returns the frame in which X is what the text says it is now, if the text defines it. */
    @Rule("107.3c")
    private Frame defined(List<Effect> effects, Frame frame) {
        return definedX(effects, queries.context(table.current(), frame))
                .map(frame::withX)
                .orElse(frame);
    }

    /** Returns the value that instructions give to X, if they define it. */
    @Rule("107.3c")
    static Optional<Integer> definedX(List<Effect> effects, Context context) {
        return effects.stream()
                .filter(Effect.XIs.class::isInstance)
                .map(Effect.XIs.class::cast)
                .findFirst()
                .map(x -> context.queries().count(x.amount(), context));
    }

    @Rule({"603.4", "608.2a"})
    private boolean isConditionTrue(ObjectView object) {
        return !(object.object().nature() instanceof Nature.StackAbility ability)
                || queries.holds(
                        ability.condition(),
                        queries.context(table.current(), Announcer.frame(object, List.of(), List.of())));
    }

    /** A spell or ability without targets can always resolve. */
    @Rule({"115.6", "608.2b"})
    private static boolean hasLegalTarget(ObjectView object, List<ChosenMode> legal) {
        return isUntargeted(object.object().announcement().modes()) || !isUntargeted(legal);
    }

    private static boolean isUntargeted(List<ChosenMode> modes) {
        return modes.stream().flatMap(mode -> mode.targets().stream()).allMatch(List::isEmpty);
    }

    @Rule({"400.7d", "608.3a", "608.3c"})
    private void enter(ObjectView spell, List<ChosenMode> modes) {
        var attachedTo = modes.stream()
                .flatMap(mode -> mode.targets().stream())
                .flatMap(List::stream)
                .findFirst();
        performer.perform(new Action.Move(
                spell.id(),
                Zone.BATTLEFIELD,
                Entry.under(spell.controller())
                        .attached(attachedTo)
                        .announced(spell.object().announcement())));
    }

    /** Removes an object that has not left the stack while it resolved. */
    @Rule({"608.2n", "608.3b", "608.3e"})
    private void leaveStack(ObjectView object) {
        if (state.object(object.id()).isPresent()) {
            performer.perform(new Action.Move(
                    object.id(), Zone.GRAVEYARD, Entry.under(object.object().owner())));
        }
    }
}
