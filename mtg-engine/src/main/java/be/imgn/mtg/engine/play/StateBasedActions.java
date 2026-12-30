package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.Supertype;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

/** Performs state-based actions. */
@GameScoped
final class StateBasedActions {
    private static final CounterKind PLUS = new CounterKind.PowerToughness(1, 1);
    private static final CounterKind MINUS = new CounterKind.PowerToughness(-1, -1);

    private final GameState state;
    private final Table table;
    private final Performer performer;
    private final Departures departures;
    private final Targeting targeting;
    private final Asker asker;

    @Inject
    StateBasedActions(
            GameState state,
            Table table,
            Performer performer,
            Departures departures,
            Targeting targeting,
            Asker asker) {
        this.state = state;
        this.table = table;
        this.performer = performer;
        this.departures = departures;
        this.targeting = targeting;
        this.asker = asker;
    }

    /**
     * Performs state-based actions until there are none left.
     *
     * @return whether there were any
     */
    @Rule("704.3")
    boolean perform() {
        var performed = false;
        while (state.players().size() > 1 && performOnce()) {
            performed = true;
        }
        return performed;
    }

    private boolean performOnce() {
        var board = table.current();
        var losers = losers();
        var actions = new ArrayList<Action>();
        actions.addAll(deaths(board));
        actions.addAll(legends(board));
        actions.addAll(unattachedAuras(board));
        checkWorlds(board);
        var changed = unattach(board);
        changed |= removeTokens(board);
        changed |= removeCounters();
        forgetDamageAndDraws();
        changed |= performer.perform(actions).anything();
        departures.leave(losers);
        return changed || !losers.isEmpty();
    }

    @Rule({"704.5a", "704.5b"})
    private List<PlayerId> losers() {
        return state.players().stream()
                .filter(player ->
                        state.player(player).life() <= 0 || state.player(player).drewFromEmptyLibrary())
                .toList();
    }

    private static List<ObjectView> permanents(Board board) {
        return board.objects().stream()
                .filter(object -> object.object().isPermanent())
                .toList();
    }

    @Rule({"704.5f", "704.5g", "704.5h"})
    private static List<Action> deaths(Board board) {
        var actions = new ArrayList<Action>();
        for (var creature : permanents(board)) {
            if (creature.characteristics().is(CardType.CREATURE)) {
                var toughness = creature.characteristics().toughness().orElse(0);
                var status = creature.object().status();
                if (toughness <= 0) {
                    actions.add(toGraveyard(creature));
                } else if (status.damage() >= toughness || status.deathtouched()) {
                    actions.add(new Action.Destroy(creature.id()));
                }
            }
        }
        return actions;
    }

    private static Action toGraveyard(ObjectView object) {
        return new Action.Move(
                object.id(), Zone.GRAVEYARD, Entry.under(object.object().owner()));
    }

    /** Lets each player keep one of several legendary permanents with the same name. */
    @Rule("704.5j")
    private List<Action> legends(Board board) {
        var groups = new LinkedHashMap<List<Object>, List<ObjectView>>();
        for (var permanent : permanents(board)) {
            if (permanent.characteristics().types().supertypes().contains(Supertype.LEGENDARY)) {
                for (var name : permanent.characteristics().names()) {
                    groups.computeIfAbsent(List.of(permanent.controller(), name), _ -> new ArrayList<>())
                            .add(permanent);
                }
            }
        }
        return groups.values().stream()
                .filter(group -> group.size() > 1)
                .flatMap(group -> {
                    var kept = asker.chooseOne(group.getFirst().controller(), Question.LEGEND, group);
                    return group.stream().filter(legend -> !legend.equals(kept));
                })
                .map(StateBasedActions::toGraveyard)
                .distinct()
                .toList();
    }

    /** The model does not know since when a permanent has been a world permanent. */
    @Rule("704.5k")
    private static void checkWorlds(Board board) {
        var worlds = permanents(board).stream()
                .filter(object -> object.characteristics().types().supertypes().contains(Supertype.WORLD))
                .count();
        if (worlds > 1) {
            throw new UnsupportedElementException(Supertype.WORLD);
        }
    }

    @Rule({"303.4c", "303.4d", "704.5m"})
    private List<Action> unattachedAuras(Board board) {
        return permanents(board).stream()
                .filter(StateBasedActions::isAura)
                .filter(aura -> aura.object()
                        .status()
                        .attachedTo()
                        .filter(targeting.enchantable(aura, board)::contains)
                        .isEmpty())
                .map(StateBasedActions::toGraveyard)
                .toList();
    }

    private static boolean isAura(ObjectView object) {
        return object.characteristics().types().subtypes().contains(EnchantmentType.AURA);
    }

    @Rule({"301.5c", "704.5n", "704.5p"})
    private boolean unattach(Board board) {
        var illegal = permanents(board).stream()
                .filter(object -> !isAura(object))
                .filter(object -> object.object()
                        .status()
                        .attachedTo()
                        .filter(attached -> !isEquipping(object, attached, board))
                        .isPresent())
                .map(ObjectView::object)
                .toList();
        illegal.forEach(object -> state.update(object.withStatus(object.status().withAttachedTo(Optional.empty()))));
        return !illegal.isEmpty();
    }

    @Rule({"301.5c", "702.16d"})
    private boolean isEquipping(ObjectView equipment, Subject attached, Board board) {
        return equipment.characteristics().types().subtypes().contains(ArtifactType.EQUIPMENT)
                && !equipment.characteristics().is(CardType.CREATURE)
                && attached instanceof ObjectId id
                && board.current(id)
                        .filter(object -> object.object().isPermanent()
                                && object.characteristics().is(CardType.CREATURE)
                                && !targeting.isProtected(object, equipment, board))
                        .isPresent();
    }

    @Rule("704.5d")
    private boolean removeTokens(Board board) {
        var tokens = board.objects().stream()
                .filter(object -> object.object().nature() instanceof Nature.Token
                        && !object.object().isPermanent())
                .toList();
        tokens.forEach(state::remove);
        return !tokens.isEmpty();
    }

    @Rule("704.5q")
    private boolean removeCounters() {
        var changed = false;
        for (var object : state.objects()) {
            var plus = object.counters().get(PLUS);
            var minus = object.counters().get(MINUS);
            if (object.isPermanent() && plus != null && minus != null) {
                var removed = Math.min(plus.count(), minus.count());
                var counters = new LinkedHashMap<>(object.counters());
                counters.put(PLUS, new Counters(plus.count() - removed, plus.timestamp()));
                counters.put(MINUS, new Counters(minus.count() - removed, minus.timestamp()));
                counters.values().removeIf(left -> left.count() == 0);
                state.update(object.withCounters(counters));
                changed = true;
            }
        }
        return changed;
    }

    /** Forgets what matters only until the next check. */
    @Rule({"704.5b", "704.5h"})
    private void forgetDamageAndDraws() {
        for (var player : state.players()) {
            if (state.player(player).drewFromEmptyLibrary()) {
                state.updatePlayer(player, drawing -> drawing.withDrewFromEmptyLibrary(false));
            }
        }
        for (var object : state.objects()) {
            if (object.status().deathtouched()) {
                state.update(object.withStatus(object.status().withDeathtouched(false)));
            }
        }
    }
}
