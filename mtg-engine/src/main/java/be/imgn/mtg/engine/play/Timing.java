package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.ActivationLimit;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** When players can do what needs their main phase, and which abilities they can activate. */
@GameScoped
final class Timing {
    private static final Set<TurnPart> MAIN = Set.of(TurnPart.PRECOMBAT_MAIN, TurnPart.POSTCOMBAT_MAIN);

    private final GameState state;
    private final Table table;
    private final Queries queries;

    @Inject
    Timing(GameState state, Table table, Queries queries) {
        this.state = state;
        this.table = table;
        this.queries = queries;
    }

    /** Returns whether a player with priority could cast a sorcery. */
    @Rule({"307.1", "307.5"})
    boolean isSorceryTime(PlayerId player) {
        return state.turn().activePlayer().equals(player)
                && MAIN.contains(state.turn().part())
                && state.zone(Zone.STACK).isEmpty();
    }

    /** Returns whether a permanent has been under control long enough, or has haste. */
    @Rule({"302.6", "702.10b", "702.10c"})
    boolean isReady(ObjectView creature) {
        return state.isSteady(creature.id()) || creature.characteristics().has(KeywordAbility.Simple.HASTE);
    }

    /** Returns the abilities that a player can activate now, as far as it does not depend on costs and targets. */
    @Rule({"602.2", "602.5"})
    List<PlayerAction.Activate> activations(PlayerId player) {
        return table.current().objects().stream()
                .filter(object -> object.controller().equals(player))
                .flatMap(object -> object.characteristics().abilities().stream()
                        .flatMap(held -> held.ability() instanceof Ability.Activated ability
                                        && object.object().zone() == zone(ability)
                                        && isAllowed(object, ability)
                                ? Stream.of(new PlayerAction.Activate(object.id(), ability))
                                : Stream.empty()))
                .distinct()
                .toList();
    }

    /**
     * Returns where an ability functions. One that costs discarding its own card functions in the hand, because that is
     * where it can be paid, and one that moves its own card functions where it moves it from.
     */
    @Rule({"113.6", "113.6j", "113.6m"})
    private static Zone zone(Ability.Activated ability) {
        var discardsItself = ability.cost().components().stream()
                .anyMatch(component -> component instanceof CostComponent.Discard discard
                        && discard.cards().equals(ObjectFilter.self()));
        if (discardsItself) {
            return Zone.HAND;
        }
        return ability.instructions() instanceof Instructions.Plain plain
                ? all(plain.effects())
                        .flatMap(effect -> effect instanceof Effect.Move move
                                        && move.objects() instanceof Selection.Every(var objects)
                                        && objects.filter().equals(ObjectFilter.self())
                                ? Stream.of(objects.zone())
                                : Stream.empty())
                        .findFirst()
                        .orElse(Zone.BATTLEFIELD)
                : Zone.BATTLEFIELD;
    }

    @Rule({"302.6", "602.5a"})
    private boolean isAllowed(ObjectView object, Ability.Activated ability) {
        return !isTooTired(object, ability)
                && !isTooNew(object, ability)
                && ability.limits().stream().allMatch(limit -> isMet(limit, object, ability));
    }

    @Rule("118.3")
    private static boolean isTooTired(ObjectView object, Ability.Activated ability) {
        return taps(ability) && object.object().status().tapped();
    }

    @Rule({"302.6", "602.5a"})
    private boolean isTooNew(ObjectView object, Ability.Activated ability) {
        return taps(ability) && object.characteristics().is(CardType.CREATURE) && !isReady(object);
    }

    private static boolean taps(Ability.Activated ability) {
        return ability.cost().components().stream().anyMatch(CostComponent.TapThis.class::isInstance);
    }

    /** Says why an ability cannot be activated. */
    String obstacle(ObjectView object, Ability.Activated ability) {
        if (isTooTired(object, ability)) {
            return "its permanent is already tapped";
        }
        return isTooNew(object, ability)
                ? "its permanent is new under the control of the player"
                : "this player, zone or time is not the right one";
    }

    @Rule({"602.5b", "602.5d"})
    private boolean isMet(ActivationLimit limit, ObjectView object, Ability.Activated ability) {
        return switch (limit) {
            case ActivationLimit.AsSorcery _ -> isSorceryTime(object.controller());
            case ActivationLimit.OnlyIf only ->
                queries.holds(only.condition(), queries.context(table.current(), Frame.of(object)));
            case ActivationLimit.TimesEachTurn times -> {
                var same = object.characteristics().abilities().stream()
                        .filter(held -> held.ability().equals(ability))
                        .count();
                if (same > 1) {
                    throw new UnsupportedElementException(ability);
                }
                yield state.activations(new PlayerAction.Activate(object.id(), ability)) < times.times();
            }
        };
    }

    /** Returns whether an activated ability is a mana ability. Drawing and milling move cards from a library. */
    @Rule("605.1a")
    static boolean isManaAbility(Ability.Activated ability) {
        return ability.instructions() instanceof Instructions.Plain plain
                && plain.targets().isEmpty()
                && all(plain.effects()).anyMatch(Timing::addsMana)
                && all(plain.effects()).noneMatch(Timing::usesLibrary);
    }

    /** Returns whether a triggered ability resolves without the stack. */
    @Rule({"605.1b", "605.4a"})
    static boolean isManaAbility(Ability.Triggered ability) {
        return ability.event() instanceof EventPattern.TappedForMana
                && ability.instructions() instanceof Instructions.Plain plain
                && plain.targets().isEmpty()
                && all(plain.effects()).anyMatch(Timing::addsMana);
    }

    private static boolean addsMana(Effect effect) {
        return effect instanceof Effect.AddMana || effect instanceof Effect.AddProducibleMana;
    }

    private static boolean usesLibrary(Effect effect) {
        return effect instanceof Effect.Draw
                || effect instanceof Effect.Mill
                || (effect instanceof Effect.Move move && move.destination() instanceof Destination.Library);
    }

    static Stream<Effect> all(List<Effect> effects) {
        return effects.stream().flatMap(effect -> Stream.concat(Stream.of(effect), all(parts(effect))));
    }

    static List<Effect> parts(Effect effect) {
        return switch (effect) {
            case Effect.May may -> may.effects();
            case Effect.Repeat process -> process.effects();
            case Effect.EachInTurn turn -> turn.effects();
            case Effect.If branch ->
                Stream.concat(branch.then().stream(), branch.otherwise().stream())
                        .toList();
            case Effect.Pay pay ->
                Stream.concat(pay.ifPaid().stream(), pay.otherwise().stream()).toList();
            case Effect.ChooseOne choice ->
                choice.options().stream().flatMap(List::stream).toList();
            case Effect.DealDamage _,
                    Effect.Destroy _,
                    Effect.Move _,
                    Effect.Sacrifice _,
                    Effect.Tap _,
                    Effect.Untap _,
                    Effect.CounterSpell _,
                    Effect.PutCounters _,
                    Effect.Draw _,
                    Effect.Mill _,
                    Effect.Search _,
                    Effect.Shuffle _,
                    Effect.Reveal _,
                    Effect.Look _,
                    Effect.ChooseCards _,
                    Effect.ChooseValue _,
                    Effect.ChooseSource _,
                    Effect.DiscardCards _,
                    Effect.Discard _,
                    Effect.GainLife _,
                    Effect.LoseLife _,
                    Effect.AddMana _,
                    Effect.DealDividedDamage _,
                    Effect.FlipCoins _,
                    Effect.ChooseWords _,
                    Effect.ChangeTarget _,
                    Effect.AddProducibleMana _,
                    Effect.SkipPhase _,
                    Effect.AddPhases _,
                    Effect.CreateTokens _,
                    Effect.Apply _,
                    Effect.Delay _ -> List.of();
        };
    }
}
