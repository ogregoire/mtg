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
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.ResolvedRule;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.ActivatedAbilities;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Spells;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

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
            // Casting, and playing cards from elsewhere than the hand: see playable
            case Continuous.AdditionalLandPlays _, Continuous.CostMore _, Continuous.CostLess _, Continuous.MayPlay _ ->
                true;
            // Paying: see the handler of mana costs and spendableAsAnyColor. Activating: see SpellCosts.ofAbility
            case Continuous.SpendOnly _, Continuous.EquipCostLess _, Continuous.SpendAsAnyColor _ -> true;
            // Casting and activating: see cantCast and cantBeActivated
            case Continuous.CantCast _, Continuous.CantBeActivated _ -> true;
            // Losing: see cantLose. Winning: see canWin. No effect of the model makes a player win yet, and a player
            // whose opponents all left wins whatever an effect says: rule 104.2a
            case Continuous.CantLose _, Continuous.CantWin _ -> true;
            // Countering
            case Continuous.CantBeCountered _ -> true;
            // Turn-based actions
            case Continuous.DoesntUntap _, Continuous.RemoveMaximumHandSize _ -> true;
            // Hidden information: see mayLookAt
            case Continuous.PlayWithRevealed _, Continuous.MayLookAt _ -> true;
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
            var part = switch (effect.when()) {
                case Condition.During during -> during.part();
                case Condition.DuringNext next -> next.part();
                default -> throw new UnsupportedElementException(effect);
            };
            if (!part.equals(UNTAP_STEP)) {
                throw new UnsupportedElementException(effect);
            }
            var context = queries.context(board, rule.frame());
            return queries.matches(effect.affected(), permanent, context)
                    && queries.holds(effect.when(), context.about(permanent.id()));
        });
    }

    /**
     * Returns whether an effect keeps a player from casting a card.
     *
     * @param cast how many spells the player already cast this turn
     */
    @Rule({"101.2", "601.3"})
    boolean cantCast(Board board, PlayerId player, ObjectView card, int cast) {
        return all(board).stream().anyMatch(rule -> {
            if (!(rule.effect() instanceof Continuous.CantCast cant)) {
                return false;
            }
            var context = queries.context(board, rule.frame());
            return queries.players(cant.players(), context).contains(player)
                    && switch (cant.spells()) {
                        case Spells.Matching matching -> queries.matches(matching.filter(), card, context);
                        case Spells.MoreThanEachTurn more -> cast >= queries.count(more.amount(), context);
                    };
        });
    }

    /** Returns whether an effect lets a player look at a card now. */
    @Rule({"406.3", "701.20e"})
    boolean mayLookAt(Board board, PlayerId player, ObjectId card) {
        return permitted(
                        board,
                        player,
                        effect -> effect instanceof Continuous.MayLookAt(var players, var cards)
                                ? Optional.of(Map.entry(players, cards))
                                : Optional.empty())
                .contains(card);
    }

    /** Returns the cards that effects let a player play from where they are, which is not the player's hand. */
    @Rule({"305.1", "601.3", "701.18b"})
    Set<ObjectId> playable(Board board, PlayerId player) {
        return permitted(
                board,
                player,
                effect -> effect instanceof Continuous.MayPlay(var players, var cards)
                        ? Optional.of(Map.entry(players, cards))
                        : Optional.empty());
    }

    /** Returns the cards of the effects that allow something to a player, who is the current player in their words. */
    @Rule("608.2f")
    private Set<ObjectId> permitted(
            Board board,
            PlayerId player,
            Function<Continuous, Optional<Map.Entry<Selection.OfPlayers, Selection.OfObjects>>> permission) {
        var cards = new LinkedHashSet<ObjectId>();
        for (var rule : all(board)) {
            var found = permission.apply(rule.effect());
            if (found.isPresent()) {
                var context = queries.context(board, rule.frame());
                if (queries.players(found.get().getKey(), context).contains(player)) {
                    queries.subjects(found.get().getValue(), context.about(player)).stream()
                            .flatMap(subject -> subject instanceof ObjectId id ? Stream.of(id) : Stream.empty())
                            .forEach(cards::add);
                }
            }
        }
        return cards;
    }

    /**
     * Returns whether a player can win the game in a certain way. Whatever makes a player win asks this first, so a new
     * way of winning cannot be added without deciding here what an effect such as "your opponents can't win the game"
     * does to it.
     */
    @Rule({"101.2", "104.2a", "104.2b"})
    boolean canWin(Board board, PlayerId player, Victory how) {
        return switch (how) {
            // This overrides all effects that would preclude that player from winning the game.
            case OPPONENTS_LEFT -> true;
        };
    }

    /** Returns whether an effect keeps a player from winning the game, for every way that effects can preclude. */
    @Rule({"101.2", "104.2b"})
    boolean cantWin(Board board, PlayerId player) {
        return all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.CantWin cant
                        && queries.players(cant.players(), queries.context(board, rule.frame()))
                                .contains(player));
    }

    /**
     * Returns whether an effect keeps a player from losing the game, with 0 or less life or after drawing from an empty
     * library.
     */
    @Rule({"101.2", "104.3b", "104.3c"})
    boolean cantLose(Board board, PlayerId player) {
        return all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.CantLose cant
                        && queries.players(cant.players(), queries.context(board, rule.frame()))
                                .contains(player));
    }

    /**
     * Returns whether an effect keeps an activated ability of an object from being activated.
     *
     * @param mana whether it is a mana ability
     */
    @Rule({"101.2", "602.5", "605.1a"})
    boolean cantBeActivated(Board board, ObjectView source, boolean mana) {
        return all(board).stream()
                .anyMatch(rule -> rule.effect() instanceof Continuous.CantBeActivated cant
                        && includes(cant.abilities(), mana)
                        && queries.matches(cant.sources(), source, queries.context(board, rule.frame())));
    }

    /**
     * Returns the types of mana that a player may spend as though it were mana of any color on the activation cost of
     * an ability.
     *
     * @param board the current game
     * @param player who activates the ability
     * @param source the object whose ability it is
     */
    @Rule({"602.1e", "609.4b"})
    Set<ManaType> spendableAsAnyColor(Board board, PlayerId player, ObjectView source) {
        var types = EnumSet.noneOf(ManaType.class);
        for (var rule : all(board)) {
            if (rule.effect() instanceof Continuous.SpendAsAnyColor spend) {
                var context = queries.context(board, rule.frame());
                var applies = switch (spend.on()) {
                    case ManaUse.ActivationCosts costs -> queries.matches(costs.sources(), source, context);
                    case ManaUse.X _ -> throw new UnsupportedElementException(spend);
                };
                if (applies && queries.players(spend.players(), context).contains(player)) {
                    types.addAll(spend.mana());
                }
            }
        }
        return types;
    }

    private static boolean includes(ActivatedAbilities abilities, boolean mana) {
        return switch (abilities) {
            case ActivatedAbilities.Any _ -> true;
            case ActivatedAbilities.ManaAbilities _ -> mana;
            case ActivatedAbilities.Except except -> !includes(except.abilities(), mana);
        };
    }

    /**
     * Returns whether an effect of a resolved spell or ability is about the next step or phase of a kind, and that one
     * is going on: the effect ends with it.
     */
    @Rule({"500.1", "611.2a"})
    boolean isAboutThisPart(ResolvedRule rule, Board board) {
        var when = switch (rule.effect()) {
            case Continuous.DoesntUntap effect -> Optional.of(effect.when());
            case Continuous.CantAttack effect -> Optional.of(effect.when());
            case Continuous.CantBlock effect -> Optional.of(effect.when());
            default -> Optional.<Condition>empty();
        };
        return when.filter(condition -> condition instanceof Condition.DuringNext
                        && queries.holds(condition, queries.context(board, rule.frame())))
                .isPresent();
    }

    private record Key(ObjectId object, int ability, Continuous effect) {}

    /** The ways in which this engine lets a player win the game. */
    @Rule({"104.2a", "104.2b"})
    enum Victory {
        /** All the opponents of the player left the game. */
        OPPONENTS_LEFT
    }
}
