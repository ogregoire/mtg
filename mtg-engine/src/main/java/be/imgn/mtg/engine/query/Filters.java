package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.card.NameChoice;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.SubtypeChoice;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Stat;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** What each filter matches. */
final class Filters {
    private Filters() {}

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Any")
    static FilterHandler any() {
        return FilterHandler.of(ObjectFilter.Any.class, (filter, object, context) -> true);
    }

    @Provides
    @Rule("205.2a")
    @IntoMap(value = FilterHandler.class, key = "OfType")
    static FilterHandler ofType() {
        return FilterHandler.of(
                ObjectFilter.OfType.class,
                (filter, object, context) -> object.characteristics().is(filter.type()));
    }

    @Provides
    @Rule("205.4a")
    @IntoMap(value = FilterHandler.class, key = "OfSupertype")
    static FilterHandler ofSupertype() {
        return FilterHandler.of(
                ObjectFilter.OfSupertype.class,
                (filter, object, context) ->
                        object.characteristics().types().supertypes().contains(filter.supertype()));
    }

    @Provides
    @Rule("205.3")
    @IntoMap(value = FilterHandler.class, key = "OfSubtype")
    static FilterHandler ofSubtype() {
        return FilterHandler.of(ObjectFilter.OfSubtype.class, (filter, object, context) -> {
            var subtypes = object.characteristics().types().subtypes();
            return switch (filter.subtype()) {
                case Subtype subtype -> subtypes.contains(subtype);
                case SubtypeChoice.ChosenCreatureType _ -> isChosen(Memory.CHOSEN_CREATURE_TYPE, subtypes, context);
            };
        });
    }

    @Provides
    @Rule("105.2")
    @IntoMap(value = FilterHandler.class, key = "OfColor")
    static FilterHandler ofColor() {
        return FilterHandler.of(ObjectFilter.OfColor.class, (filter, object, context) -> {
            var colors = object.characteristics().colors();
            return switch (filter.color()) {
                case Color color -> colors.contains(color);
                case ColorChoice.ChosenColor _ -> isChosen(Memory.CHOSEN_COLOR, colors, context);
            };
        });
    }

    @Provides
    @Rule("702.1d")
    @IntoMap(value = FilterHandler.class, key = "WithKeyword")
    static FilterHandler withKeyword() {
        return FilterHandler.of(
                ObjectFilter.WithKeyword.class,
                (filter, object, context) -> object.characteristics().has(filter.keyword()));
    }

    @Provides
    @Rule("201.2a")
    @IntoMap(value = FilterHandler.class, key = "WithName")
    static FilterHandler withName() {
        return FilterHandler.of(ObjectFilter.WithName.class, (filter, object, context) -> {
            var names = object.characteristics().names();
            return switch (filter.name()) {
                case Named name -> names.contains(name);
                case NameChoice.ChosenCardName _ -> isChosen(Memory.CHOSEN_CARD_NAME, names, context);
            };
        });
    }

    @Provides
    @Rule({"208.1", "202.3"})
    @IntoMap(value = FilterHandler.class, key = "WithStat")
    static FilterHandler withStat() {
        return FilterHandler.of(ObjectFilter.WithStat.class, (filter, object, context) -> {
            var value = Queries.stat(filter.stat(), object);
            var other = context.queries().count(filter.amount(), context);
            return value.isPresent() && Queries.compare(value.getAsInt(), filter.comparison(), other);
        });
    }

    @Provides
    @Rule({"109.4", "108.4a"})
    @IntoMap(value = FilterHandler.class, key = "ControlledBy")
    static FilterHandler controlledBy() {
        return FilterHandler.of(
                ObjectFilter.ControlledBy.class,
                (filter, object, context) ->
                        context.queries().players(filter.players(), context).contains(object.controller()));
    }

    @Provides
    @Rule("108.3")
    @IntoMap(value = FilterHandler.class, key = "OwnedBy")
    static FilterHandler ownedBy() {
        return FilterHandler.of(
                ObjectFilter.OwnedBy.class,
                (filter, object, context) -> context.queries()
                        .players(filter.players(), context)
                        .contains(object.object().owner()));
    }

    /** A card that nobody was said to exile matches no player. */
    @Provides
    @Rule({"406.2", "607.2b"})
    @IntoMap(value = FilterHandler.class, key = "ExiledBy")
    static FilterHandler exiledBy() {
        return FilterHandler.of(
                ObjectFilter.ExiledBy.class,
                (filter, object, context) -> object.object().zone() == Zone.EXILE
                        && object.object()
                                .announcement()
                                .memory()
                                .get(Memory.EXILED_BY)
                                .filter(context.queries().players(filter.players(), context)::contains)
                                .isPresent());
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Among")
    static FilterHandler among() {
        return FilterHandler.of(
                ObjectFilter.Among.class,
                (filter, object, context) ->
                        context.queries().subjects(filter.objects(), context).contains(object.id()));
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Subject")
    static FilterHandler subject() {
        return reference(Selection.Subject.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "FromEvent")
    static FilterHandler fromEvent() {
        return reference(Selection.FromEvent.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "It")
    static FilterHandler it() {
        return reference(Selection.Each.It.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "This")
    static FilterHandler thisObject() {
        return reference(Selection.This.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Enchanted")
    static FilterHandler enchanted() {
        return reference(Selection.Enchanted.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Equipped")
    static FilterHandler equipped() {
        return reference(Selection.Equipped.class);
    }

    @Provides
    @Rule({"301.5a", "701.3a"})
    @IntoMap(value = FilterHandler.class, key = "AttachedTo")
    static FilterHandler attachedTo() {
        return FilterHandler.of(
                ObjectFilter.AttachedTo.class,
                (filter, object, context) -> object.object().isPermanent()
                        && object.object()
                                .status()
                                .attachedTo()
                                .filter(context.queries().subjects(filter.object(), context)::contains)
                                .isPresent());
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Found")
    static FilterHandler found() {
        return reference(Selection.Found.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Revealed")
    static FilterHandler revealed() {
        return reference(Selection.Revealed.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "LastRevealed")
    static FilterHandler lastRevealed() {
        return reference(Selection.LastRevealed.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "JustExiled")
    static FilterHandler justExiled() {
        return reference(Selection.JustExiled.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "LookedAt")
    static FilterHandler lookedAt() {
        return reference(Selection.LookedAt.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "ChosenCards")
    static FilterHandler chosenCards() {
        return reference(Selection.ChosenCards.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Sacrificed")
    static FilterHandler sacrificed() {
        return reference(Selection.Sacrificed.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Created")
    static FilterHandler created() {
        return reference(Selection.Created.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "ChosenSource")
    static FilterHandler chosenSource() {
        return reference(Selection.ChosenSource.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Exiled")
    static FilterHandler exiled() {
        return reference(Selection.Exiled.class);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "ExiledWith")
    static FilterHandler exiledWith() {
        return reference(Selection.ExiledWith.class);
    }

    /** A card that names no kind means a counter of any kind. */
    @Provides
    @Rule("122.1")
    @IntoMap(value = FilterHandler.class, key = "WithCounter")
    static FilterHandler withCounter() {
        return FilterHandler.of(
                ObjectFilter.WithCounter.class,
                (filter, object, context) -> Queries.counters(filter.kind(), object) > 0);
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "MovedTo")
    static FilterHandler movedTo() {
        return reference(Selection.MovedTo.class);
    }

    /** A reference matches the objects that it refers to. */
    private static <T extends Selection.Reference> FilterHandler reference(Class<T> type) {
        return FilterHandler.of(
                type,
                (reference, object, context) ->
                        context.queries().subjects(reference, context).contains(object.id()));
    }

    @Rule({"113.3b", "113.3c"})
    private static boolean isAbility(ObjectView object, Nature.StackAbility.Kind kind) {
        return object.object().zone() == Zone.STACK
                && object.object().nature() instanceof Nature.StackAbility ability
                && ability.kind() == kind;
    }

    @Provides
    @Rule({"110.5", "508.1k", "509.1g", "111.1", "112.1", "113.3b", "113.3c"})
    @IntoMap(value = FilterHandler.class, key = "State")
    static FilterHandler state() {
        return FilterHandler.of(ObjectFilter.State.class, (filter, object, context) -> switch (filter) {
            case TAPPED -> object.object().status().tapped();
            case UNTAPPED ->
                object.object().isPermanent() && !object.object().status().tapped();
            case ATTACKING -> object.object().status().combat().orElse(null) instanceof CombatRole.Attacking;
            case BLOCKING -> object.object().status().combat().orElse(null) instanceof CombatRole.Blocking;
            case TOKEN -> object.object().nature().isToken();
            case SPELL ->
                object.object().zone() == Zone.STACK && !(object.object().nature() instanceof Nature.StackAbility);
            case ACTIVATED_ABILITY -> isAbility(object, Nature.StackAbility.Kind.ACTIVATED);
            case TRIGGERED_ABILITY -> isAbility(object, Nature.StackAbility.Kind.TRIGGERED);
            case CARD -> object.object().nature() instanceof Nature.Card;
        });
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "Not")
    static FilterHandler opposite() {
        return FilterHandler.of(
                ObjectFilter.Not.class,
                (filter, object, context) -> !context.queries().matches(filter.filter(), object, context));
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "AllOf")
    static FilterHandler allOf() {
        return FilterHandler.of(
                ObjectFilter.AllOf.class,
                (filter, object, context) -> filter.filters().stream()
                        .allMatch(part -> context.queries().matches(part, object, context)));
    }

    @Provides
    @Rule("109.1")
    @IntoMap(value = FilterHandler.class, key = "AnyOf")
    static FilterHandler anyOf() {
        return FilterHandler.of(
                ObjectFilter.AnyOf.class,
                (filter, object, context) -> filter.filters().stream()
                        .anyMatch(part -> context.queries().matches(part, object, context)));
    }

    @Rule("607.2d")
    private static <T> boolean isChosen(Memory.Key<Optional<T>> key, Set<?> values, Context context) {
        return context.frame().memory().get(key).filter(values::contains).isPresent();
    }

    @Provides
    @Rule("508.1b")
    @IntoMap(value = FilterHandler.class, key = "AttackingPlayers")
    static FilterHandler attackingPlayers() {
        return FilterHandler.of(
                ObjectFilter.AttackingPlayers.class,
                (filter, object, context) ->
                        object.object().status().combat().orElse(null) instanceof CombatRole.Attacking role
                                && role.attacked()
                                        .filter(context.queries().players(filter.players(), context)::contains)
                                        .isPresent());
    }

    @Provides
    @Rule("608.2i")
    @IntoMap(value = FilterHandler.class, key = "Did")
    static FilterHandler did() {
        return FilterHandler.of(
                ObjectFilter.Did.class,
                (filter, object, context) -> context.queries()
                        .history(filter.period(), context)
                        .anyMatch(event -> event.subject().equals(object.id())
                                && context.queries().matches(filter.event(), event, context)));
    }

    /**
     * An object is also not "another" when it is what the other object became as the ability triggered: the card in the
     * graveyard of a creature whose ability triggered when it died is that same creature card.
     */
    @Provides
    @Rule({"109.2", "400.7", "603.10a"})
    @IntoMap(value = FilterHandler.class, key = "Other")
    static FilterHandler other() {
        return FilterHandler.of(
                ObjectFilter.Other.class,
                (filter, object, context) -> context.queries().objects(filter.than(), context).stream()
                        .noneMatch(
                                than -> than.id().equals(object.id()) || becameAsItTriggered(than, object, context)));
    }

    /** Returns whether the event of the ability moved one object to another zone, where it is the other object. */
    @Rule({"400.7", "603.10a"})
    private static boolean becameAsItTriggered(ObjectView before, ObjectView after, Context context) {
        return context.frame().event().stream()
                .anyMatch(event -> event instanceof GameEvent.ZoneChange change
                        && change.before()
                                .filter(moved -> moved.id().equals(before.id()))
                                .isPresent()
                        && change.after()
                                .filter(moved -> moved.id().equals(after.id()))
                                .isPresent());
    }

    @Provides
    @Rule("109.3")
    @IntoMap(value = FilterHandler.class, key = "SharesWith")
    static FilterHandler sharesWith() {
        return FilterHandler.of(ObjectFilter.SharesWith.class, (filter, object, context) -> {
            var own = values(filter.characteristic(), object);
            return context.queries().objects(filter.other(), context).stream()
                    .anyMatch(other -> !Collections.disjoint(own, values(filter.characteristic(), other)));
        });
    }

    private static Set<?> values(Characteristic characteristic, ObjectView object) {
        return switch (characteristic) {
            case COLOR -> object.characteristics().colors();
            case CREATURE_TYPE ->
                object.characteristics().types().subtypes().stream()
                        .filter(CreatureType.class::isInstance)
                        .collect(Collectors.toSet());
            case NAME -> object.characteristics().names();
            case CARD_TYPE -> object.characteristics().types().cardTypes();
            case MANA_VALUE ->
                Queries.stat(Stat.MANA_VALUE, object).stream().boxed().collect(Collectors.toSet());
            case POWER -> Queries.stat(Stat.POWER, object).stream().boxed().collect(Collectors.toSet());
            case TOUGHNESS ->
                Queries.stat(Stat.TOUGHNESS, object).stream().boxed().collect(Collectors.toSet());
        };
    }

    @Provides
    @Rule("115.9a")
    @IntoMap(value = FilterHandler.class, key = "WithSingleTarget")
    static FilterHandler withSingleTarget() {
        return FilterHandler.of(
                ObjectFilter.WithSingleTarget.class,
                (filter, object, context) -> object.object().announcement().modes().stream()
                                .flatMap(mode -> mode.targets().stream())
                                .mapToInt(List::size)
                                .sum()
                        == 1);
    }

    /**
     * The damage counts whichever object now matches the description of its source: an Equipment that moved since then
     * makes the creature that it is attached to now the "equipped creature".
     */
    @Provides
    @Rule({"120.1", "608.2i"})
    @IntoMap(value = FilterHandler.class, key = "DealtDamageBy")
    static FilterHandler dealtDamageBy() {
        return FilterHandler.of(
                ObjectFilter.DealtDamageBy.class,
                (filter, object, context) -> context.board()
                        .state()
                        .historyOf(filter.period())
                        .anyMatch(event -> event instanceof GameEvent.DamageToPermanent damage
                                && damage.permanent().id().equals(object.id())
                                && context.queries().matches(filter.sources(), damage.source(), context)));
    }

    /**
     * Objects that are tied all have the lowest or the greatest number. An object without the number is not compared.
     */
    @Provides
    @Rule({"109.2", "202.3"})
    @IntoMap(value = FilterHandler.class, key = "WithExtreme")
    static FilterHandler withExtreme() {
        return FilterHandler.of(ObjectFilter.WithExtreme.class, (filter, object, context) -> {
            var own = Queries.stat(filter.stat(), object);
            if (own.isEmpty() || !context.queries().matches(filter.among(), object, context)) {
                return false;
            }
            var others = context.board().objects().stream()
                    .filter(other -> other.object().zone() == object.object().zone()
                            && context.queries().matches(filter.among(), other, context))
                    .flatMapToInt(other -> Queries.stat(filter.stat(), other).stream());
            return switch (filter.extreme()) {
                case LOWEST -> others.noneMatch(value -> value < own.getAsInt());
                case GREATEST -> others.noneMatch(value -> value > own.getAsInt());
            };
        });
    }

    /** The source of an ability is the object that it comes from, as it is now or as it last was. */
    @Provides
    @Rule({"113.7", "113.7a"})
    @IntoMap(value = FilterHandler.class, key = "FromSource")
    static FilterHandler fromSource() {
        return FilterHandler.of(
                ObjectFilter.FromSource.class,
                (filter, object, context) -> object.object().nature() instanceof Nature.StackAbility ability
                        && context.queries()
                                .matches(filter.source(), context.board().known(ability.source()), context));
    }
}
