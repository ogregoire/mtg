package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.query.ZoneChanges;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Finds the continuous effects that change the rules of the game or replace events. */
@Singleton
final class RuleEffects {
    private static final Set<CardType> SPELLS_ONLY = Set.of(CardType.INSTANT, CardType.SORCERY);
    private static final TurnPeriod UNTAP_STEP = new TurnPeriod.Step(TurnPart.UNTAP);

    private final Queries queries;

    @Inject
    RuleEffects(Queries queries) {
        this.queries = queries;
    }

    /** Returns every such effect that applies now. */
    @Rule({"604.2", "613.11"})
    List<ActiveRule> all(Board board) {
        var rules = new ArrayList<ActiveRule>();
        for (var object : board.objects()) {
            rules.addAll(of(object, board));
        }
        for (var rule : board.state().rules()) {
            rules.add(new ActiveRule(rule.timestamp(), rule.frame(), rule.effect(), Optional.of(rule)));
        }
        return rules;
    }

    /** Returns the effects of the static abilities of one object. */
    @Rule("611.3a")
    List<ActiveRule> of(ObjectView object, Board board) {
        var rules = new ArrayList<ActiveRule>();
        var frame = Frame.of(object);
        var abilities = object.characteristics().abilities();
        for (var i = 0; i < abilities.size(); i++) {
            for (var ability : abilities.get(i).meaning()) {
                for (var effect : effects(ability, queries.context(board, frame))) {
                    if (functions(object, effect)) {
                        rules.add(new ActiveRule(new Key(object.id(), i, effect), frame, effect, Optional.empty()));
                    }
                }
            }
        }
        return rules;
    }

    private List<Continuous> effects(Ability ability, Context context) {
        return switch (ability) {
            case Ability.Static fixed
            when queries.holds(fixed.condition(), context) ->
                fixed.effects().stream().filter(RuleEffects::changesRules).toList();
            case Ability.Static _, Ability.Spell _, Ability.Activated _, Ability.Triggered _ -> List.of();
        };
    }

    /**
     * Returns whether an effect is not one for the layers. A new type of effect must be added here only together with
     * the code that applies it, because nothing else would notice that it is missing.
     */
    @Rule("613.11")
    private static boolean changesRules(Continuous effect) {
        return switch (effect) {
            case Continuous.Modify _ -> false;
            // Replacements
            case Continuous.Replace _, Continuous.Prevent _, Continuous.CantBeDestroyed _ -> true;
            // Combat
            case Continuous.CantAttack _,
                    Continuous.MustAttack _,
                    Continuous.AttackDespiteDefender _,
                    Continuous.CantBlock _,
                    Continuous.CantBeBlocked _,
                    Continuous.MustBlock _,
                    Continuous.AdditionalBlocks _,
                    Continuous.MayAssignAsUnblocked _ -> true;
            // Targeting
            case Continuous.CantBeTargeted _, Continuous.PlayersHave _ -> true;
            // Casting
            case Continuous.AdditionalLandPlays _, Continuous.CostMore _, Continuous.CostLess _ -> true;
            // Countering
            case Continuous.CantBeCountered _ -> true;
            // Turn-based actions
            case Continuous.DoesntUntap _, Continuous.RemoveMaximumHandSize _ -> true;
            // Hidden information
            case Continuous.PlayWithRevealed _ -> true;
        };
    }

    /** An ability about the object itself moving from a zone functions in that zone. */
    @Rule({"113.6", "113.6d", "113.6g", "113.6m"})
    private static boolean functions(ObjectView object, Continuous effect) {
        var zone = object.object().zone();
        if (effect instanceof Continuous.CantBeCountered cant && cant.spells().equals(ObjectFilter.self())) {
            return zone == Zone.STACK;
        }
        if (effect instanceof Continuous.CostLess less && less.spells().equals(new Selection.This())) {
            return zone == Zone.STACK;
        }
        var leaving = effect instanceof Continuous.Replace replace
                ? ZoneChanges.of(replace.event())
                        .filter(change ->
                                change.objects().equals(ObjectFilter.self()) && change.to() != Zone.BATTLEFIELD)
                : Optional.<EventPattern.ZoneChange>empty();
        if (leaving.isPresent()) {
            return leaving.get().from().includes(zone);
        }
        var spellOnly = object.characteristics().types().cardTypes().stream().anyMatch(SPELLS_ONLY::contains);
        return zone == (spellOnly ? Zone.STACK : Zone.BATTLEFIELD);
    }

    /** Returns whether something is forbidden to an object, or otherwise true for it. */
    boolean apply(Board board, ObjectView object, Function<Continuous, Optional<ObjectFilter>> affected) {
        return all(board).stream()
                .anyMatch(rule -> affected.apply(rule.effect())
                        .filter(filter -> queries.matches(filter, object, queries.context(board, rule.frame())))
                        .isPresent());
    }

    /**
     * Returns whether an effect keeps a permanent from untapping during the untap step that is going on. Only effects
     * that are about the untap step are implemented: another one would also stop the effects that untap.
     */
    @Rule("502.3")
    boolean keepsFromUntapping(Board board, ObjectView permanent) {
        return all(board).stream().anyMatch(rule -> {
            if (!(rule.effect() instanceof Continuous.DoesntUntap effect)) {
                return false;
            }
            if (!(effect.when() instanceof Condition.During during)
                    || !during.part().equals(UNTAP_STEP)) {
                throw new UnsupportedElementException(effect);
            }
            var context = queries.context(board, rule.frame());
            return queries.matches(effect.affected(), permanent, context)
                    && queries.holds(effect.when(), context.about(permanent.id()));
        });
    }

    private record Key(ObjectId object, int ability, Continuous effect) {}
}
