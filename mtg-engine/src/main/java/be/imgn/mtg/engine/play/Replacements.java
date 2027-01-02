package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.query.ZoneChanges;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.ResolvedRule;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Applies replacement and prevention effects to everything that is about to happen. */
@GameScoped
final class Replacements {
    private final GameState state;
    private final Table table;
    private final Zones zones;
    private final Arrivals arrivals;
    private final RuleEffects rules;
    private final Queries queries;
    private final Asker asker;
    private final Handlers<ReplacementHandler> handlers;
    private Set<Object> inherited = Set.of();
    private Optional<Together> together = Optional.empty();

    @Inject
    Replacements(Table table, Zones zones, Arrivals arrivals, Asker asker, Map<String, ReplacementHandler> handlers) {
        this.state = table.state();
        this.table = table;
        this.zones = zones;
        this.arrivals = arrivals;
        this.rules = table.rules();
        this.queries = table.queries();
        this.asker = asker;
        this.handlers = new Handlers<>(handlers);
    }

    /**
     * Returns the actions that really happen: what replacement effects make of them, each only once, in the order that
     * the players choose.
     */
    @Rule({"614.1", "704.7"})
    List<Action> actual(List<Action> actions) {
        return arrivals.arrange(withoutRepetition(apply(actions)));
    }

    /** Several causes can move, destroy, tap or untap the same object, which happens only once. */
    @Rule("704.7")
    private static List<Action> withoutRepetition(List<Action> actions) {
        var once = new LinkedHashSet<Action>();
        return actions.stream()
                .filter(action -> switch (action) {
                    case Action.Move _,
                            Action.Destroy _,
                            Action.Tap _,
                            Action.Untap _,
                            Action.Regenerate _,
                            Action.Discard _ -> once.add(action);
                    default -> true;
                })
                .toList();
    }

    /** Follows effects that replace an event, to which the same replacement effects can't apply again. */
    @Rule("614.5")
    void following(Set<Object> applied, Runnable effects) {
        var before = inherited;
        inherited = applied;
        try {
            effects.run();
        } finally {
            inherited = before;
        }
    }

    /** Returns what really happens. An action that consists of others is followed by these. */
    @Rule({"614.6", "616.1"})
    List<Action> apply(List<Action> actions) {
        var outer = together;
        var simultaneous = new Together(new LinkedHashMap<>(), new LinkedHashMap<>());
        together = Optional.of(simultaneous);
        var happening = new ArrayList<Action>();
        try {
            shieldOrder(actions).forEach(action -> happening.addAll(apply(action, inherited)));
        } finally {
            together = outer;
        }
        simultaneous.used().forEach(state::use);
        simultaneous
                .prevented()
                .forEach((rule, prevented) -> happening.addAll(apply(afterwards(rule, prevented), inherited)));
        return Stream.of(happening, lifeLoss(happening), lifelink(happening))
                .flatMap(List::stream)
                .toList();
    }

    @Rule({"614.5", "616.1f"})
    private List<Action> apply(Action action, Set<Object> applied) {
        if (!happens(action)) {
            return List.of();
        }
        if (action instanceof Action.Instead instead) {
            return List.of(new Action.Instead(instead.player(), instead.effects(), instead.frame(), applied));
        }
        var prospect = prospect(action);
        var applicable = prospect.map(event -> applicable(event, applied)).orElse(List.of()).stream()
                .filter(rule -> canBeRegenerated(action) || !isRegeneration(rule))
                .toList();
        if (applicable.isEmpty()) {
            var all = new ArrayList<Action>();
            all.add(action);
            for (var part : consequences(action)) {
                all.addAll(apply(part, inherited));
            }
            return all;
        }
        var chooser = affected(action);
        var rule = asker.chooseOne(chooser, Question.REPLACEMENT, first(applicable));
        var result = result(rule, action, prospect.orElseThrow().board());
        rule.resolved().ifPresent(resolved -> use(rule, resolved, result.used()));
        notePrevented(rule, action, result);
        var newApplied = new LinkedHashSet<>(applied);
        newApplied.add(rule.key());
        return result.actions().stream()
                .flatMap(changed -> apply(changed, newApplied).stream())
                .toList();
    }

    /**
     * Uses a shield. One for "the next time" a source would deal damage prevents all the damage that the source deals
     * at that time, so it is used up only after all simultaneous damage.
     */
    @Rule("615.8")
    private void use(ActiveRule rule, ResolvedRule resolved, int used) {
        var isNextTime = rule.effect() instanceof Continuous.Prevent prevention
                && prevention.uses() == Uses.ONCE
                && prevention.amount() instanceof Prevented.All;
        if (isNextTime && together.isPresent()) {
            together.get().used().put(resolved.timestamp(), used);
        } else {
            state.use(resolved.timestamp(), used);
        }
    }

    /** Counts the damage that a prevention effect with an additional effect prevents. */
    @Rule("615.5")
    private void notePrevented(ActiveRule rule, Action action, ReplacementHandler.Result result) {
        if (rule.effect() instanceof Continuous.Prevent prevention
                && !prevention.then().isEmpty()
                && action instanceof Action.Damage damage
                && together.isPresent()) {
            var left = result.actions().stream()
                    .mapToInt(changed -> changed instanceof Action.Damage rest ? rest.amount() : 0)
                    .sum();
            together.get().prevented().merge(rule, damage.amount() - left, Integer::sum);
        }
    }

    /** Returns the additional effect of a prevention effect, which happens right after the damage was prevented. */
    @Rule("615.5")
    private static Action afterwards(ActiveRule rule, int prevented) {
        var frame = rule.frame();
        return new Action.Instead(
                frame.you(),
                ((Continuous.Prevent) rule.effect()).then(),
                frame.with(frame.memory().with(Memory.PREVENTED, Optional.of(prevented))),
                Set.of());
    }

    /** Returns the life that damage makes players lose. It is lost at once, so each loss counts the ones before it. */
    @Rule({"120.3a", "120.4c"})
    private List<Action> lifeLoss(List<Action> actions) {
        var losses = new ArrayList<Action>();
        var earlier = new LinkedHashMap<PlayerId, Integer>();
        for (var action : actions) {
            if (action instanceof Action.Damage damage && damage.recipient() instanceof PlayerId player) {
                var loss = new Action.LoseLife(player, damage.amount(), true, earlier.getOrDefault(player, 0));
                for (var result : apply(loss, inherited)) {
                    losses.add(result);
                    if (result instanceof Action.LoseLife lost) {
                        earlier.merge(lost.player(), lost.amount(), Integer::sum);
                    }
                }
            }
        }
        return losses;
    }

    /** Returns the life that damage makes players gain, at once for all the damage of one source. */
    @Rule({"120.3f", "702.15b", "702.15e"})
    private List<Action> lifelink(List<Action> actions) {
        var gains = new LinkedHashMap<ObjectId, Action.GainLife>();
        for (var action : actions) {
            if (action instanceof Action.Damage damage
                    && damage.source().characteristics().has(KeywordAbility.Simple.LIFELINK)) {
                gains.merge(
                        damage.source().id(),
                        new Action.GainLife(damage.source().controller(), damage.amount()),
                        (one, other) -> new Action.GainLife(one.player(), one.amount() + other.amount()));
            }
        }
        return gains.values().stream()
                .flatMap(gain -> apply(gain, inherited).stream())
                .toList();
    }

    /**
     * Returns the effects of which one must be chosen first: those that make an object enter as a copy, if there are
     * any. Self-replacement effects and effects on the controller of what enters are not implemented, and nothing in
     * the model makes one.
     */
    @Rule({"616.1c", "616.1e"})
    private static List<ActiveRule> first(List<ActiveRule> applicable) {
        var copies = applicable.stream()
                .filter(rule -> rule.effect() instanceof Continuous.Replace replace && copies(replace.replacement()))
                .toList();
        return copies.isEmpty() ? applicable : copies;
    }

    private static boolean copies(Replacement replacement) {
        return replacement instanceof Replacement.EnterAsCopy
                || (replacement instanceof Replacement.May may && copies(may.replacement()));
    }

    private static boolean isRegeneration(ActiveRule rule) {
        return rule.effect() instanceof Continuous.Replace replace
                && replace.replacement() instanceof Replacement.Regenerate;
    }

    @Rule("701.19c")
    private static boolean canBeRegenerated(Action action) {
        return action instanceof Action.Destroy destroy && destroy.canBeRegenerated();
    }

    private ReplacementHandler.Result result(ActiveRule rule, Action action, Board board) {
        var remaining = rule.resolved().map(ResolvedRule::remaining).orElse(ResolvedRule.UNLIMITED);
        var proposal = new ReplacementHandler.Proposal(
                action,
                queries.context(board, rule.frame()),
                remaining,
                asker,
                (contained, same) -> handlers.of(contained).replace(contained, same));
        return switch (rule.effect()) {
            case Continuous.Prevent prevention -> ReplacementHandlers.prevent(prevention, proposal);
            case Continuous.Replace replace ->
                handlers.of(replace.replacement()).replace(replace.replacement(), proposal);
            default -> throw new IllegalArgumentException("not a replacement or prevention effect: " + rule);
        };
    }

    /** Returns whether an action happens at all. */
    @Rule({"101.3", "119.10", "120.8", "614.17"})
    private boolean happens(Action action) {
        var exists = switch (action.affected()) {
            case PlayerId player -> isInGame(player);
            case ObjectId object -> state.object(object).isPresent();
        };
        return exists && action.size() > 0 && isPossible(action);
    }

    @Rule({"701.26a", "701.26b"})
    private boolean isPossible(Action action) {
        return switch (action) {
            case Action.Move move -> isInGame(move.entry().controller()) || !isControlled(move.to());
            case Action.Destroy destroy -> canBeDestroyed(destroy.permanent());
            case Action.Damage damage -> canBeDealtDamage(damage.recipient());
            case Action.Tap tap -> isPermanent(tap.permanent()) && !isTapped(tap.permanent());
            case Action.Untap untap -> isPermanent(untap.permanent()) && isTapped(untap.permanent());
            case Action.Regenerate regenerate -> isPermanent(regenerate.permanent());
            case Action.Discard discard -> isInHand(discard.card());
            case Action.Attach attach -> isPermanent(attach.permanent());
            default -> true;
        };
    }

    private boolean isInGame(PlayerId player) {
        return state.players().contains(player);
    }

    @Rule("800.4b")
    private static boolean isControlled(Zone zone) {
        return zone == Zone.BATTLEFIELD || zone == Zone.STACK;
    }

    private boolean isPermanent(ObjectId object) {
        return state.object(object).filter(GameObject::isPermanent).isPresent();
    }

    @Rule("701.9a")
    private boolean isInHand(ObjectId object) {
        return state.object(object).filter(found -> found.zone() == Zone.HAND).isPresent();
    }

    private boolean isTapped(ObjectId object) {
        return state.object(object).filter(found -> found.status().tapped()).isPresent();
    }

    @Rule("702.12b")
    private boolean canBeDestroyed(ObjectId object) {
        var board = table.current();
        return isPermanent(object)
                && rules.all(board).stream()
                        .noneMatch(rule -> rule.effect() instanceof Continuous.CantBeDestroyed cant
                                && queries.matches(
                                        cant.objects(), board.known(object), queries.context(board, rule.frame())));
    }

    @Rule("120.1a")
    private boolean canBeDealtDamage(Subject recipient) {
        return switch (recipient) {
            case PlayerId _ -> true;
            case ObjectId object ->
                table.current()
                        .current(object)
                        .filter(found -> found.object().isPermanent()
                                && found.characteristics().is(CardType.CREATURE))
                        .isPresent();
        };
    }

    /** Returns the other actions that an action consists of, or has as its result. */
    @Rule({"120.3a", "616.1g", "701.6a", "701.8a", "701.9a"})
    private List<Action> consequences(Action action) {
        return switch (action) {
            case Action.Destroy destroy -> {
                var object = table.current().known(destroy.permanent());
                yield List.of(new Action.Move(object.id(), Zone.GRAVEYARD, Entry.under(object.controller())));
            }
            case Action.Counter counter -> {
                var spell = table.current().known(counter.spell());
                yield List.of(new Action.Move(
                        spell.id(), Zone.GRAVEYARD, Entry.under(spell.object().owner())));
            }
            case Action.Discard discard -> {
                var card = table.current().known(discard.card());
                yield List.of(new Action.Move(
                        card.id(), Zone.GRAVEYARD, Entry.under(card.object().owner())));
            }
            default -> List.of();
        };
    }

    /** Returns who chooses which effect applies first. */
    @Rule("616.1")
    private PlayerId affected(Action action) {
        return switch (action.affected()) {
            case PlayerId player -> player;
            case ObjectId object -> table.current().known(object).controller();
        };
    }

    /** Returns the event that would happen, or empty if no pattern can describe it. */
    private Optional<Prospect> prospect(Action action) {
        var board = table.current();
        return switch (action) {
            case Action.Move move -> {
                var before = board.known(move.object());
                yield entering(() -> zones.move(before, move), Optional.of(before));
            }
            case Action.Create create -> entering(() -> Optional.of(zones.create(create)), Optional.empty());
            case Action.Destroy destroy -> during(board, new GameEvent.Destruction(board.known(destroy.permanent())));
            case Action.Counter counter -> during(board, new GameEvent.Countered(board.known(counter.spell())));
            case Action.Discard discard ->
                during(board, new GameEvent.Discard(board.known(discard.card()), state.cause()));
            case Action.Damage damage -> during(board, event(damage, board));
            case Action.GainLife gain -> during(board, new GameEvent.LifeGain(gain.player(), gain.amount()));
            case Action.LoseLife loss ->
                during(
                        board,
                        new GameEvent.LifeLoss(
                                loss.player(),
                                loss.amount(),
                                loss.fromDamage(),
                                state.player(loss.player()).life() - loss.earlier() - loss.amount()));
            case Action.Draw draw -> during(board, new GameEvent.CardDraw(draw.player()));
            case Action.Tap _, Action.Flip _ -> during(board, simple(action, board));
            case Action.Untap _,
                    Action.PutCounters _,
                    Action.RemoveCounters _,
                    Action.Regenerate _,
                    Action.Instead _,
                    Action.Attach _ -> Optional.empty();
        };
    }

    private static GameEvent simple(Action action, Board board) {
        return switch (action) {
            case Action.Tap tap -> new GameEvent.BecameTapped(board.known(tap.permanent()));
            case Action.Flip flip -> new GameEvent.CoinToss(flip.player());
            default -> throw new IllegalArgumentException(action.toString());
        };
    }

    private static Optional<Prospect> during(Board board, GameEvent event) {
        return Optional.of(new Prospect(event, board, Optional.empty()));
    }

    static GameEvent event(Action.Damage damage, Board board) {
        return switch (damage.recipient()) {
            case PlayerId player ->
                new GameEvent.DamageToPlayer(damage.source(), player, damage.amount(), damage.combat());
            case ObjectId object ->
                new GameEvent.DamageToPermanent(damage.source(), board.known(object), damage.amount(), damage.combat());
        };
    }

    /** Tries a move, to see the object as it would exist in its new zone. */
    @Rule("614.12")
    private Optional<Prospect> entering(Supplier<Optional<ObjectId>> move, Optional<ObjectView> before) {
        var snapshot = state.snapshot();
        try {
            return move.get().map(id -> {
                var board = table.calculate();
                var after = board.known(id);
                return new Prospect(
                        new GameEvent.ZoneChange(before, Optional.of(after), state.cause()), board, Optional.of(after));
            });
        } finally {
            snapshot.restore();
        }
    }

    /**
     * Returns the replacement effects that apply to an event. An object that enters the battlefield replaces that
     * itself only with effects about nothing but itself.
     */
    @Rule({"107.3m", "614.12", "616.2"})
    private List<ActiveRule> applicable(Prospect prospect, Set<Object> applied) {
        var candidates = new ArrayList<>(rules.all(table.current()));
        prospect.entering()
                .ifPresent(object -> rules.of(object, prospect.board()).stream()
                        .filter(rule -> rule.effect() instanceof Continuous.Replace replace
                                && ZoneChanges.of(replace.event())
                                        .filter(change -> change.objects().equals(ObjectFilter.self()))
                                        .isPresent())
                        .map(rule -> withXOfSpell(rule, object))
                        .forEach(candidates::add));
        return candidates.stream()
                .filter(rule -> !applied.contains(rule.key()))
                .filter(rule -> watched(rule.effect())
                        .filter(pattern -> descriptions(prospect.event())
                                .anyMatch(event -> queries.matches(
                                        pattern, event, queries.context(prospect.board(), rule.frame()))))
                        .isPresent())
                .toList();
    }

    /**
     * For a replacement effect of the object that enters, X is the value that was chosen for the spell that becomes
     * that object, although X is 0 for the permanent itself.
     */
    @Rule("107.3m")
    private static ActiveRule withXOfSpell(ActiveRule rule, ObjectView entering) {
        var frame = rule.frame();
        var x = entering.object().announcement().x();
        return new ActiveRule(
                rule.key(),
                new Frame(frame.source(), frame.you(), frame.targets(), frame.event(), x, frame.memory()),
                rule.effect(),
                rule.resolved());
    }

    /** The events that a replacement or prevention effect watches for. */
    @Rule({"614.1", "615.1"})
    private static Optional<EventPattern> watched(Continuous effect) {
        return switch (effect) {
            case Continuous.Replace replace -> Optional.of(replace.event());
            case Continuous.Prevent prevention -> Optional.of(prevention.damage());
            default -> Optional.empty();
        };
    }

    /** Describes damage to one recipient also as damage that a source deals, for texts that name no recipient. */
    @Rule({"120.1", "615.1"})
    private static Stream<GameEvent> descriptions(GameEvent event) {
        return switch (event) {
            case GameEvent.DamageToPermanent damage ->
                Stream.of(event, new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
            case GameEvent.DamageToPlayer damage ->
                Stream.of(event, new GameEvent.DamageDealt(damage.source(), damage.amount(), damage.combat()));
            default -> Stream.of(event);
        };
    }

    /** Lets a player choose which of several simultaneous damage a shield prevents first. */
    @Rule("615.7")
    private List<Action> shieldOrder(List<Action> actions) {
        var ordered = new ArrayList<>(actions);
        var byRecipient = new LinkedHashMap<Subject, List<Action>>();
        for (var action : actions) {
            if (action instanceof Action.Damage damage && happens(damage)) {
                byRecipient
                        .computeIfAbsent(damage.recipient(), _ -> new ArrayList<>())
                        .add(damage);
            }
        }
        byRecipient.values().stream()
                .filter(damage -> damage.size() > 1 && isShielded(damage))
                .forEach(damage -> {
                    ordered.removeAll(damage);
                    ordered.addAll(asker.order(affected(damage.getFirst()), Question.DAMAGE_ORDER, damage));
                });
        return ordered;
    }

    private boolean isShielded(List<Action> damage) {
        return damage.stream()
                .flatMap(action -> prospect(action).stream())
                .flatMap(prospect -> applicable(prospect, inherited).stream())
                .anyMatch(rule -> rule.effect() instanceof Continuous.Prevent prevention
                        && prevention.amount() instanceof Prevented.Total);
    }

    /** What simultaneous events did to shields: how much of each was used, and how much damage each prevented. */
    @Rule({"615.5", "615.8"})
    private record Together(Map<Long, Integer> used, Map<ActiveRule, Integer> prevented) {}

    /** An event that would happen, with the board to look at and the object that would enter a zone, if any. */
    private record Prospect(GameEvent event, Board board, Optional<ObjectView> entering) {}
}
