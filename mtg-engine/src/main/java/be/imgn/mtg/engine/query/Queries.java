package be.imgn.mtg.engine.query;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.Handlers;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Location;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.ObjectSet;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Place;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Stream;

/** Answers questions about the game that are asked with elements of the model. */
@Singleton
public final class Queries {
    private final Handlers<FilterHandler> filters;
    private final Handlers<SelectionHandler> selections;
    private final Handlers<AmountHandler> amounts;
    private final Handlers<ConditionHandler> conditions;
    private final Handlers<PatternHandler> patterns;

    @Inject
    Queries(
            Map<String, FilterHandler> filters,
            Map<String, SelectionHandler> selections,
            Map<String, AmountHandler> amounts,
            Map<String, ConditionHandler> conditions,
            Map<String, PatternHandler> patterns) {
        this.filters = new Handlers<>(filters);
        this.selections = new Handlers<>(selections);
        this.amounts = new Handlers<>(amounts);
        this.conditions = new Handlers<>(conditions);
        this.patterns = new Handlers<>(patterns);
    }

    /**
     * Creates the context for a phrase that asks for no choices.
     *
     * @param board the objects
     * @param frame what the words of the spell or ability refer to
     * @return the context
     */
    public Context context(Board board, Frame frame) {
        return new Context(this, board, frame, Choices.NONE);
    }

    /**
     * Returns whether an object matches a filter.
     *
     * @param filter the filter
     * @param object the object
     * @param context what the filter refers to
     * @return whether it matches
     */
    public boolean matches(ObjectFilter filter, ObjectView object, Context context) {
        return filters.of(filter).matches(filter, object, context);
    }

    /**
     * Returns whether an event matches a pattern.
     *
     * @param pattern the pattern
     * @param event the event
     * @param context what the pattern refers to
     * @return whether it matches
     */
    @Rule("603.2")
    public boolean matches(EventPattern pattern, GameEvent event, Context context) {
        return patterns.of(pattern).matches(pattern, event, context);
    }

    /**
     * Returns whether an event is compared with a pattern as the game was just before the event.
     *
     * @param pattern the pattern
     * @param event the event
     * @return whether it looks back in time
     */
    @Rule({"603.10", "603.10a"})
    public boolean looksBack(EventPattern pattern, GameEvent event) {
        if (pattern instanceof EventPattern.AnyOf any) {
            return any.patterns().stream().anyMatch(part -> looksBack(part, event));
        }
        if (pattern instanceof EventPattern.CausedBy caused) {
            return looksBack(caused.event(), event);
        }
        if (pattern instanceof EventPattern.Discard discard) {
            return discard.cards().equals(ObjectFilter.self());
        }
        var hidden = Set.of(Zone.HAND, Zone.LIBRARY);
        return event instanceof GameEvent.ZoneChange moved
                && ZoneChanges.of(pattern).map(EventPattern.ZoneChange::from).orElse(Place.Anywhere.ANYWHERE)
                        instanceof Location from
                && (from.zone() == Zone.BATTLEFIELD
                        || from.zone() == Zone.GRAVEYARD
                        || (!hidden.contains(from.zone())
                                && moved.after()
                                        .filter(after ->
                                                hidden.contains(after.object().zone()))
                                        .isPresent()));
    }

    /**
     * Returns whether an object is in a place. The zone of a player holds only what that player owns.
     *
     * @param place the place
     * @param object the object
     * @param context what the place refers to
     * @return true if it is there
     */
    @Rule({"400.1", "400.3"})
    public boolean isIn(Place place, ObjectView object, Context context) {
        return place.includes(object.object().zone())
                && (!(place instanceof PlayerZone own)
                        || players(own.player(), context)
                                .contains(object.object().owner()));
    }

    /**
     * Returns the objects of a kind, in their zone.
     *
     * @param objects the zone and the filter
     * @param context what the filter refers to
     * @return the objects
     */
    @Rule({"109.2", "109.2a", "108.2", "108.2b"})
    public List<ObjectView> all(Objects objects, Context context) {
        return context.board().objects().stream()
                .filter(object -> isIn(objects.zone(), object, context))
                .filter(object -> !object.object().isCeasingToExist())
                .filter(object -> matches(objects.filter(), object, context))
                .toList();
    }

    /**
     * Returns the objects of a group.
     *
     * @param objects the group
     * @param context what the group refers to
     * @return the objects
     */
    @Rule("608.2h")
    public List<ObjectView> members(ObjectSet objects, Context context) {
        return switch (objects) {
            case Objects kind -> all(kind, context);
            case Selection.OfObjects selection -> objects(selection, context);
        };
    }

    /**
     * Returns the objects and players that a selection refers to.
     *
     * @param selection the selection
     * @param context what the selection refers to
     * @return the objects and players
     */
    public List<Subject> subjects(Selection selection, Context context) {
        return selections.of(selection).select(selection, context);
    }

    /**
     * Returns the objects that a selection refers to, as they are or as they last existed.
     *
     * @param selection the selection
     * @param context what the selection refers to
     * @return the objects
     */
    @Rule("608.2h")
    public List<ObjectView> objects(Selection.OfObjects selection, Context context) {
        return subjects(selection, context).stream()
                .flatMap(subject -> subject instanceof ObjectId id ? Stream.of(id) : Stream.empty())
                .map(id -> information(id, context))
                .toList();
    }

    /** An ability that triggered on a permanent leaving the battlefield uses the permanent as it last existed there. */
    @Rule({"603.10", "608.2h"})
    private static ObjectView information(ObjectId id, Context context) {
        return context.frame().event().stream()
                .flatMap(event -> event instanceof GameEvent.ZoneChange change ? Stream.of(change) : Stream.empty())
                .filter(change ->
                        change.after().filter(after -> after.id().equals(id)).isPresent())
                .flatMap(change -> change.before().stream())
                .filter(before -> before.object().isPermanent())
                .findFirst()
                .orElseGet(() -> context.board().known(id));
    }

    /**
     * Returns the players that a selection refers to.
     *
     * @param selection the selection
     * @param context what the selection refers to
     * @return the players
     */
    public List<PlayerId> players(Selection.OfPlayers selection, Context context) {
        return subjects(selection, context).stream()
                .flatMap(subject -> subject instanceof PlayerId id ? Stream.of(id) : Stream.empty())
                .toList();
    }

    /**
     * Returns the value of an amount.
     *
     * @param amount the amount
     * @param context what the amount refers to
     * @return the value, which can be negative
     */
    @Rule("107.1b")
    public int count(Amount amount, Context context) {
        return amounts.of(amount).count(amount, context);
    }

    /**
     * Returns whether a condition is true.
     *
     * @param condition the condition
     * @param context what the condition refers to
     * @return whether it is true
     */
    public boolean holds(Condition condition, Context context) {
        return conditions.of(condition).holds(condition, context);
    }

    /**
     * Returns the events of a period. What happened "this way" is what happened since the instructions began.
     *
     * @param period the period
     * @param context the instructions that ask
     * @return the events, in order
     */
    @Rule({"608.2c", "608.2i"})
    public Stream<GameEvent> history(Period period, Context context) {
        var state = context.board().state();
        if (period != Period.THIS_WAY) {
            return state.historyOf(period);
        }
        return state.historySince(
                context.frame().memory().get(Memory.SINCE).orElseThrow(() -> new UnsupportedElementException(period)));
    }

    /**
     * Compares two numbers.
     *
     * @param left the first number
     * @param comparison how to compare them
     * @param right the second number
     * @return whether the comparison is true
     */
    static boolean compare(int left, Comparison comparison, int right) {
        return switch (comparison) {
            case LESS -> left < right;
            case AT_MOST -> left <= right;
            case EQUAL -> left == right;
            case AT_LEAST -> left >= right;
            case GREATER -> left > right;
        };
    }

    /**
     * Returns a numeric characteristic of an object.
     *
     * @param stat the characteristic
     * @param object the object
     * @return the value, or empty if the object does not have that characteristic
     */
    static OptionalInt stat(Stat stat, ObjectView object) {
        return switch (stat) {
            case POWER -> object.characteristics().power();
            case TOUGHNESS -> object.characteristics().toughness();
            case MANA_VALUE -> OptionalInt.of(manaValue(object));
        };
    }

    /**
     * Returns how many counters of a kind an object has.
     *
     * @param kind the kind, or any kind
     * @param object the object
     * @return the number of counters
     */
    @Rule("122.1")
    public static int counters(CounterKind kind, ObjectView object) {
        var counters = object.object().counters();
        if (kind instanceof CounterKind.AnyKind) {
            return counters.values().stream().mapToInt(Counters::count).sum();
        }
        return counters.containsKey(kind) ? counters.get(kind).count() : 0;
    }

    @Rule({"202.3", "202.3a", "202.3e", "202.3f", "202.3g"})
    private static int manaValue(ObjectView object) {
        if (!(object.characteristics().cost() instanceof PrintedCost.Mana mana)) {
            return 0;
        }
        var x = object.object().zone() == Zone.STACK
                ? object.object().announcement().x()
                : 0;
        return mana.cost().symbols().stream()
                .mapToInt(symbol -> manaValue(symbol, x))
                .sum();
    }

    @Rule({"202.3e", "202.3f", "202.3g"})
    private static int manaValue(ManaSymbol symbol, int x) {
        return switch (symbol) {
            case ManaSymbol.Generic generic -> generic.amount();
            case ManaSymbol.Special.X -> x;
            case ManaSymbol.MonocoloredHybrid hybrid -> Math.max(1, manaValue(hybrid.other(), x));
            case ManaType _, ManaSymbol.Hybrid _, ManaSymbol.Phyrexian _ -> 1;
            case ManaSymbol.Special.SNOW_MANA -> 1;
        };
    }

    /**
     * Returns the cards that have the greatest or the lowest value among the cards of a comparison: two or more of them
     * are tied.
     *
     * @param condition the comparison
     * @param context what the cards are described in
     * @return the cards at that end of the range
     */
    @Rule({"202.3", "608.2c"})
    public static List<ObjectView> tied(Condition.Tied condition, Context context) {
        var cards = context.queries().objects(condition.cards(), context);
        var values = cards.stream()
                .flatMapToInt(card -> Queries.stat(condition.stat(), card).stream())
                .summaryStatistics();
        var wanted = condition.extreme() == Extreme.LOWEST ? values.getMin() : values.getMax();
        return cards.stream()
                .filter(card -> Queries.stat(condition.stat(), card).stream().anyMatch(value -> value == wanted))
                .toList();
    }
}
