package be.imgn.mtg.engine.layer;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Layer;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Size;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What each modification does, and in which layer. */
final class Modifications {
    private static final Characteristic POWER = Characteristic.POWER;
    private static final Characteristic TOUGHNESS = Characteristic.TOUGHNESS;
    private static final Set<Characteristic> SUPPORTED = Set.of(POWER, TOUGHNESS, Characteristic.CREATURE_TYPE);

    private Modifications() {}

    @Provides
    @Rule("707.2")
    @IntoMap(value = ModificationHandler.class, key = "BecomeCopy")
    static ModificationHandler becomeCopy() {
        return ModificationHandler.of(
                Modification.BecomeCopy.class,
                (modification, context, origin) -> new Change.Copy(context.queries()
                        .objects(modification.original(), context)
                        .getFirst()
                        .copiable()));
    }

    @Provides
    @Rule("613.1b")
    @IntoMap(value = ModificationHandler.class, key = "ChangeController")
    static ModificationHandler changeController() {
        return ModificationHandler.of(
                Modification.ChangeController.class,
                (modification, context, origin) -> new Change.SetController(context.queries()
                        .players(modification.player(), context)
                        .getFirst()));
    }

    @Provides
    @Rule({"613.1d", "205.1b"})
    @IntoMap(value = ModificationHandler.class, key = "AddTypes")
    static ModificationHandler addTypes() {
        return ModificationHandler.of(
                Modification.AddTypes.class,
                (modification, context, origin) -> new Change.AddTypes(modification.types()));
    }

    @Provides
    @Rule({"205.1b", "205.3d", "613.1d"})
    @IntoMap(value = ModificationHandler.class, key = "AddSubtypes")
    static ModificationHandler addSubtypes() {
        return ModificationHandler.of(
                Modification.AddSubtypes.class,
                (modification, context, origin) -> new Change.AddSubtypes(modification.subtypes()));
    }

    /**
     * The object has what the other object has now. Without exactly one other object, nothing changes. Power and
     * toughness come together; any other characteristic than these and the creature types is not supported.
     */
    @Provides
    @Rule({"608.2h", "613.1d", "613.4b"})
    @IntoMap(value = ModificationHandler.class, key = "HaveCharacteristics")
    static ModificationHandler haveCharacteristics() {
        return ModificationHandler.ofSeveral(
                Modification.HaveCharacteristics.class, (modification, context, origin) -> {
                    var others = context.queries().objects(modification.of(), context);
                    var wanted = Set.copyOf(modification.characteristics());
                    if (!SUPPORTED.containsAll(wanted) || wanted.contains(POWER) != wanted.contains(TOUGHNESS)) {
                        throw new UnsupportedElementException(modification);
                    }
                    if (others.size() != 1) {
                        return List.of();
                    }
                    var other = others.getFirst().characteristics();
                    var changes = new ArrayList<Change>();
                    if (wanted.contains(POWER)
                            && other.power().isPresent()
                            && other.toughness().isPresent()) {
                        changes.add(new Change.SetPowerToughness(
                                Layer.SET_POWER_TOUGHNESS,
                                other.power().getAsInt(),
                                other.toughness().getAsInt()));
                    }
                    if (wanted.contains(Characteristic.CREATURE_TYPE)) {
                        changes.add(new Change.SetCreatureTypes(
                                other.types().subtypes().stream()
                                        .filter(CreatureType.class::isInstance)
                                        .collect(Collectors.toSet()),
                                false));
                    }
                    return changes;
                });
    }

    @Provides
    @Rule({"613.1d", "205.1a"})
    @IntoMap(value = ModificationHandler.class, key = "SetTypes")
    static ModificationHandler setTypes() {
        return ModificationHandler.of(
                Modification.SetTypes.class,
                (modification, context, origin) -> new Change.SetTypes(modification.types()));
    }

    @Provides
    @Rule("305.7")
    @IntoMap(value = ModificationHandler.class, key = "SetBasicLandTypes")
    static ModificationHandler setBasicLandTypes() {
        return ModificationHandler.of(
                Modification.SetBasicLandTypes.class,
                (modification, context, origin) -> new Change.SetBasicLandTypes(modification.types()));
    }

    @Provides
    @Rule({"613.1e", "105.3"})
    @IntoMap(value = ModificationHandler.class, key = "AddColors")
    static ModificationHandler addColors() {
        return ModificationHandler.of(
                Modification.AddColors.class,
                (modification, context, origin) -> new Change.AddColors(modification.colors()));
    }

    @Provides
    @Rule({"613.1e", "105.3"})
    @IntoMap(value = ModificationHandler.class, key = "SetColors")
    static ModificationHandler setColors() {
        return ModificationHandler.of(
                Modification.SetColors.class, (modification, context, origin) -> colors(modification, context));
    }

    @Provides
    @Rule({"613.1f", "613.7a"})
    @IntoMap(value = ModificationHandler.class, key = "GainAbility")
    static ModificationHandler gainAbility() {
        return ModificationHandler.of(
                Modification.GainAbility.class,
                (modification, context, origin) -> new Change.GainAbility(
                        new HeldAbility(chosen(modification.ability(), context), origin.timestamp())));
    }

    /**
     * The object gains each activated ability that the other objects have now, also those that keywords stand for and
     * those of their basic land types. The abilities say "this", so they are about the object that has them.
     */
    @Provides
    @Rule({"113.3b", "201.5", "613.1f", "613.7a"})
    @IntoMap(value = ModificationHandler.class, key = "GainActivatedAbilities")
    static ModificationHandler gainActivatedAbilities() {
        return ModificationHandler.ofSeveral(
                Modification.GainActivatedAbilities.class,
                (modification, context, origin) -> context.queries().objects(modification.of(), context).stream()
                        .flatMap(other -> other.characteristics().abilitiesOf(Ability.Activated.class))
                        .<Change>map(ability -> new Change.GainAbility(new HeldAbility(ability, origin.timestamp())))
                        .toList());
    }

    /** Protection from the color of a player's choice is protection from the color that was chosen. */
    @Rule({"608.2d", "702.16a"})
    private static WrittenAbility chosen(WrittenAbility ability, Context context) {
        var color = context.frame().memory().get(Memory.CHOSEN_COLOR);
        return ability instanceof KeywordAbility.Protection(ObjectFilter.OfColor(ColorChoice.ChosenColor _))
                        && color.isPresent()
                ? new KeywordAbility.Protection(new ObjectFilter.OfColor(color.get()))
                : ability;
    }

    @Provides
    @Rule({"613.1f", "113.10b"})
    @IntoMap(value = ModificationHandler.class, key = "LoseKeyword")
    static ModificationHandler loseKeyword() {
        return ModificationHandler.of(
                Modification.LoseKeyword.class,
                (modification, context, origin) -> new Change.LoseAbility(modification.keyword()));
    }

    @Provides
    @Rule({"613.1f", "113.10"})
    @IntoMap(value = ModificationHandler.class, key = "LoseAllAbilities")
    static ModificationHandler loseAllAbilities() {
        return ModificationHandler.of(
                Modification.LoseAllAbilities.class, (modification, context, origin) -> new Change.LoseAllAbilities());
    }

    @Provides
    @Rule({"613.4a", "613.4b"})
    @IntoMap(value = ModificationHandler.class, key = "SetPowerAndToughness")
    static ModificationHandler setPowerAndToughness() {
        return ModificationHandler.of(Modification.SetPowerAndToughness.class, (modification, context, origin) -> {
            var queries = context.queries();
            var layer = origin.defining() ? Layer.DEFINED_POWER_TOUGHNESS : Layer.SET_POWER_TOUGHNESS;
            return switch (modification.size()) {
                case Size.Each(var amount) -> {
                    var both = queries.count(amount, context);
                    yield new Change.SetPowerToughness(layer, both, both);
                }
                case Size.PowerAndToughness(var power, var toughness) ->
                    new Change.SetPowerToughness(
                            layer, queries.count(power, context), queries.count(toughness, context));
                case Size.Power(var power) -> new Change.SetPower(layer, queries.count(power, context));
            };
        });
    }

    @Provides
    @Rule("613.4c")
    @IntoMap(value = ModificationHandler.class, key = "AddPowerAndToughness")
    static ModificationHandler addPowerAndToughness() {
        return ModificationHandler.of(
                Modification.AddPowerAndToughness.class,
                (modification, context, origin) -> add(modification, 1, context));
    }

    @Provides
    @Rule("613.4c")
    @IntoMap(value = ModificationHandler.class, key = "ForEach")
    static ModificationHandler forEach() {
        return ModificationHandler.of(
                Modification.ForEach.class,
                (modification, context, origin) ->
                        add(modification.change(), context.queries().count(modification.count(), context), context));
    }

    private static Change add(Modification.AddPowerAndToughness change, int times, Context context) {
        var queries = context.queries();
        return switch (change.size()) {
            case Size.Each(var amount) -> {
                var both = times * queries.count(amount, context);
                yield new Change.AddPowerToughness(both, both);
            }
            case Size.PowerAndToughness(var power, var toughness) ->
                new Change.AddPowerToughness(
                        times * queries.count(power, context), times * queries.count(toughness, context));
        };
    }

    @Provides
    @Rule("613.4d")
    @IntoMap(value = ModificationHandler.class, key = "SwitchPowerToughness")
    static ModificationHandler switchPowerToughness() {
        return ModificationHandler.of(
                Modification.SwitchPowerToughness.class,
                (modification, context, origin) -> new Change.SwitchPowerToughness());
    }

    /** A color that nobody chose changes nothing. */
    @Rule({"105.3", "607.2d"})
    private static Change colors(Modification.SetColors modification, Context context) {
        var colors = new LinkedHashSet<Color>();
        for (var choice : modification.colors()) {
            switch (choice) {
                case Color color -> colors.add(color);
                case ColorChoice.ChosenColor _ -> {
                    var chosen = context.frame().memory().get(Memory.CHOSEN_COLOR);
                    if (chosen.isEmpty()) {
                        return new Change.AddColors(Set.of());
                    }
                    colors.add(chosen.get());
                }
            }
        }
        return new Change.SetColors(colors);
    }

    @Provides
    @Rule({"612.1", "613.1c"})
    @IntoMap(value = ModificationHandler.class, key = "ReplaceWord")
    static ModificationHandler replaceWord() {
        return ModificationHandler.of(Modification.ReplaceWord.class, (modification, context, origin) -> {
            var words = context.frame().memory().get(Memory.WORDS);
            if (words.isEmpty()) {
                throw new UnsupportedElementException(modification);
            }
            return new Change.ReplaceWord(words.getFirst(), words.getLast());
        });
    }
}
