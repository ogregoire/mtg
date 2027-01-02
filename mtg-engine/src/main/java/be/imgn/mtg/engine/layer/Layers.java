package be.imgn.mtg.engine.layer;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.Characteristics;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Layer;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Determines the characteristics and the controller of every object, by applying all continuous effects in layers. */
@Rule("613.1")
@Singleton
public final class Layers {
    private static final Map<LandType, HeldAbility> MANA_ABILITIES = mapCopy(new EnumMap<>(Map.of(
            LandType.PLAINS, manaAbility(ManaType.WHITE),
            LandType.ISLAND, manaAbility(ManaType.BLUE),
            LandType.SWAMP, manaAbility(ManaType.BLACK),
            LandType.MOUNTAIN, manaAbility(ManaType.RED),
            LandType.FOREST, manaAbility(ManaType.GREEN))));

    private final Handlers<ModificationHandler> modifications;
    private final Queries queries;

    @Inject
    Layers(Map<String, ModificationHandler> modifications, Queries queries) {
        this.modifications = new Handlers<>(modifications);
        this.queries = queries;
    }

    /**
     * Determines what an effect of a resolving spell or ability does, once and for all.
     *
     * @param modifications the changes, as the model describes them
     * @param context what they refer to
     * @param timestamp the timestamp of the effect
     * @return the changes
     */
    @Rule({"611.2d", "613.7b"})
    public List<Change> resolve(List<Modification> modifications, Context context, long timestamp) {
        var origin = new ModificationHandler.Origin(timestamp, false);
        return changes(
                modifications,
                modification -> this.modifications.of(modification).resolve(modification, context, origin));
    }

    /**
     * Returns what the modifications of one effect do together. When the effect says that the object is still of a
     * subtype, the object keeps all its prior types, so the creature types that the effect gives it are added.
     */
    @Rule("205.1b")
    static List<Change> changes(List<Modification> modifications, Function<Modification, List<Change>> resolve) {
        var keeps = modifications.stream().anyMatch(Modification.AddSubtypes.class::isInstance);
        return modifications.stream()
                .flatMap(modification -> resolve.apply(modification).stream())
                .map(change -> keeps && change instanceof Change.SetCreatureTypes set ? set.keepingOthers() : change)
                .toList();
    }

    /**
     * Determines how every object looks now.
     *
     * @param state the state of the game
     * @param printed the printed characteristics that were needed before in the same game
     * @return all objects, with their characteristics
     */
    @Rule("613.5")
    public Board apply(GameState state, Printed printed) {
        var board = new Board(
                state,
                state.objects().stream()
                        .map(object -> printed(
                                object,
                                object.isFaceDown() ? PrintedCharacteristics.FACE_DOWN : printed.of(object.nature())))
                        .toList());
        var sources = new EffectSources(modifications, queries);
        for (var layer : Layer.values()) {
            board = apply(layer, board, sources);
        }
        return new Board(state, board.objects().stream().map(Layers::finish).toList());
    }

    /** Applies the effects of one layer, those of characteristic-defining abilities first. */
    @Rule({"613.3", "613.8c"})
    private static Board apply(Layer layer, Board start, EffectSources sources) {
        var board = start;
        var applied = new HashSet<Application.Key>();
        var pending = pending(layer, board, sources, applied);
        while (!pending.isEmpty()) {
            var current = board;
            var next = Dependencies.next(pending, effect -> sources.in(layer, effect.applyTo(current)));
            board = next.applyTo(current);
            sources.start(next, current);
            applied.add(next.key());
            pending = pending(layer, board, sources, applied);
        }
        return layer == Layer.TYPE ? withIntrinsicAbilities(board) : board;
    }

    private static List<Application> pending(
            Layer layer, Board board, EffectSources sources, Set<Application.Key> applied) {
        var pending = sources.in(layer, board).values().stream()
                .filter(effect -> !applied.contains(effect.key()))
                .toList();
        var defining = pending.stream().filter(Application::defining).toList();
        return defining.isEmpty() ? pending : defining;
    }

    private static ObjectView printed(GameObject object, Characteristics characteristics) {
        return new ObjectView(object, characteristics, characteristics, object.controller());
    }

    /** Gives every land the mana abilities of its basic land types. */
    @Rule("305.6")
    private static Board withIntrinsicAbilities(Board board) {
        var lands = board.objects().stream()
                .filter(object -> object.characteristics().is(CardType.LAND))
                .map(ObjectView::id)
                .collect(Collectors.toSet());
        return board.with(lands, land -> {
            var abilities = new ArrayList<>(land.characteristics().abilities());
            MANA_ABILITIES.forEach((type, ability) -> {
                if (land.characteristics().types().subtypes().contains(type)) {
                    abilities.add(ability);
                }
            });
            return land.with(land.characteristics().withAbilities(abilities));
        });
    }

    @Rule("305.6")
    private static HeldAbility manaAbility(ManaType mana) {
        var ability = new Ability.Activated(
                new Cost(List.of(new CostComponent.Tap(new Selection.This()))),
                Instructions.of(new Effect.AddMana(new Selection.You(), new ProducedMana.Symbols(List.of(mana)))),
                List.of());
        return new HeldAbility(ability, 0);
    }

    /** Takes power and toughness from everything that cannot have them, and gives them to every creature. */
    @Rule({"208.3", "208.5"})
    private static ObjectView finish(ObjectView object) {
        var characteristics = object.characteristics();
        if (characteristics.is(CardType.CREATURE)) {
            return object.with(characteristics.withPowerToughness(
                    OptionalInt.of(characteristics.power().orElse(0)),
                    OptionalInt.of(characteristics.toughness().orElse(0))));
        }
        if (object.object().isPermanent()) {
            return object.with(characteristics.withPowerToughness(OptionalInt.empty(), OptionalInt.empty()));
        }
        return object.with(characteristics.withPowerToughness(
                object.copiable().power(), object.copiable().toughness()));
    }
}
