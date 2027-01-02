package be.imgn.mtg.engine.layer;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Layer;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Finds the continuous effects that apply in a layer. */
final class EffectSources {
    private static final Set<CardType> SPELLS_ONLY = Set.of(CardType.INSTANT, CardType.SORCERY);

    private final Handlers<ModificationHandler> modifications;
    private final Queries queries;
    private final Map<Application.Key, Started> started = new LinkedHashMap<>();

    EffectSources(Handlers<ModificationHandler> modifications, Queries queries) {
        this.modifications = modifications;
        this.queries = queries;
    }

    /** Remembers which objects an effect applies to, because these stay the same in the later layers. */
    @Rule("613.6")
    void start(Application application, Board board) {
        var effect = statics(board).get(application.key());
        if (effect != null) {
            started.putIfAbsent(
                    application.key(), new Started(effect, application.changes().keySet()));
        }
    }

    /** Returns the effects of a layer, given what the effects before them did. */
    Map<Application.Key, Application> in(Layer layer, Board board) {
        var applications = new LinkedHashMap<Application.Key, Application>();
        var statics = new LinkedHashMap<Application.Key, StaticEffect>();
        started.forEach((key, effect) -> statics.put(key, effect.effect()));
        statics.putAll(statics(board));
        statics.forEach((key, effect) -> {
            var frame = effect.frame();
            if (!changes(effect, layer, board, frame.about(frame.source())).isEmpty()) {
                var changes = new LinkedHashMap<ObjectId, List<Change>>();
                for (var object : objects(key, effect, board)) {
                    changes.put(object, changes(effect, layer, board, frame.about(object)));
                }
                applications.put(
                        key,
                        new Application(
                                key,
                                effect.origin().timestamp(),
                                effect.origin().defining(),
                                false,
                                changes));
            }
        });
        for (var application : locked(board)) {
            var changes = new LinkedHashMap<ObjectId, List<Change>>();
            application.changes().forEach((object, all) -> {
                var some =
                        all.stream().filter(change -> change.layer() == layer).toList();
                if (!some.isEmpty()) {
                    changes.put(object, some);
                }
            });
            if (!changes.isEmpty()) {
                applications.put(
                        application.key(),
                        new Application(application.key(), application.timestamp(), false, true, changes));
            }
        }
        return applications;
    }

    private Set<ObjectId> objects(Application.Key key, StaticEffect effect, Board board) {
        var earlier = started.get(key);
        if (earlier != null) {
            return earlier.objects();
        }
        return queries.objects(effect.modify().objects(), queries.context(board, effect.frame())).stream()
                .map(ObjectView::id)
                .filter(id -> board.current(id).isPresent())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private List<Change> changes(StaticEffect effect, Layer layer, Board board, Frame frame) {
        var context = queries.context(board, frame);
        return Layers.changes(
                        effect.modify().modifications(),
                        modification -> modifications.of(modification).resolve(modification, context, effect.origin()))
                .stream()
                .filter(change -> change.layer() == layer)
                .toList();
    }

    /** Returns the effects of the static abilities that objects have at this point. */
    @Rule({"604.2", "611.3b", "613.7a"})
    private Map<Application.Key, StaticEffect> statics(Board board) {
        var effects = new LinkedHashMap<Application.Key, StaticEffect>();
        for (var object : board.objects()) {
            for (var held : object.characteristics().abilities()) {
                for (var ability : held.meaning()) {
                    if (ability instanceof Ability.Static fixed) {
                        add(object, held, fixed, board, effects);
                    }
                }
            }
        }
        return effects;
    }

    private void add(
            ObjectView object,
            HeldAbility held,
            Ability.Static ability,
            Board board,
            Map<Application.Key, StaticEffect> effects) {
        for (var effect : ability.effects()) {
            if (effect instanceof Continuous.Modify modify) {
                add(object, held, ability, modify, board, effects);
            }
        }
    }

    private void add(
            ObjectView object,
            HeldAbility held,
            Ability.Static ability,
            Continuous.Modify modify,
            Board board,
            Map<Application.Key, StaticEffect> effects) {
        var defining = isCharacteristicDefining(held, ability, modify);
        var key = key(object, ability, effects.keySet());
        var frame = Frame.of(object);
        var functions = defining || functions(object);
        if (functions
                && (started.containsKey(key) || queries.holds(ability.condition(), queries.context(board, frame)))) {
            rejectCopying(modify);
            var timestamp = Math.max(object.object().timestamp(), held.since());
            effects.put(key, new StaticEffect(frame, modify, new ModificationHandler.Origin(timestamp, defining)));
        }
    }

    private static Application.Key key(ObjectView object, Ability ability, Set<Application.Key> taken) {
        var ordinal = 0;
        while (taken.contains(new Application.Key(object.id(), ability, ordinal))) {
            ordinal++;
        }
        return new Application.Key(object.id(), ability, ordinal);
    }

    /** The values that such an effect copies are determined only when it starts to apply, which is not supported. */
    @Rule("707.2c")
    private static void rejectCopying(Continuous.Modify modify) {
        for (var modification : modify.modifications()) {
            if (modification instanceof Modification.BecomeCopy) {
                throw new UnsupportedElementException(modify);
            }
        }
    }

    @Rule("113.6")
    private static boolean functions(ObjectView object) {
        var spellOnly = object.characteristics().types().cardTypes().stream().anyMatch(SPELLS_ONLY::contains);
        return object.object().zone() == (spellOnly ? Zone.STACK : Zone.BATTLEFIELD);
    }

    @Rule("604.3a")
    private static boolean isCharacteristicDefining(
            HeldAbility held, Ability.Static ability, Continuous.Modify modify) {
        return held.since() == 0
                && ability.condition() instanceof Condition.Always
                && modify.objects() instanceof Selection.This
                && modify.modifications().stream()
                        .allMatch(modification -> modification instanceof Modification.SetPowerAndToughness
                                || modification instanceof Modification.SetColors
                                || modification instanceof Modification.AddColors);
    }

    /** Returns the effects of resolved spells and abilities, and of counters: what they do is already determined. */
    @Rule({"611.2c", "613.7b"})
    private static List<Application> locked(Board board) {
        var applications = new ArrayList<Application>();
        for (var effect : board.state().effects()) {
            applications.add(new Application(
                    new Application.Key(effect, effect, 0),
                    effect.timestamp(),
                    false,
                    true,
                    effect.objects().stream().collect(Collectors.toMap(id -> id, _ -> effect.changes()))));
        }
        for (var object : board.objects()) {
            object.object()
                    .counters()
                    .forEach((kind, counters) -> applications.add(new Application(
                            new Application.Key(object.id(), kind, 0),
                            counters.timestamp(),
                            false,
                            true,
                            Map.of(object.id(), counterChanges(kind, counters)))));
        }
        return applications;
    }

    @Rule({"122.1a", "122.1b", "613.7c"})
    private static List<Change> counterChanges(CounterKind kind, Counters counters) {
        return switch (kind) {
            case CounterKind.PowerToughness each ->
                List.of(new Change.AddPowerToughness(
                        each.power() * counters.count(), each.toughness() * counters.count()));
            case CounterKind.Keyword keyword ->
                List.of(new Change.GainAbility(new HeldAbility(keyword.keyword(), counters.timestamp())));
            case CounterKind.Marker _ -> List.of();
            case CounterKind.AnyKind _ -> throw new IllegalArgumentException("A counter on an object has a kind");
        };
    }

    private record StaticEffect(Frame frame, Continuous.Modify modify, ModificationHandler.Origin origin) {}

    private record Started(StaticEffect effect, Set<ObjectId> objects) {}
}
