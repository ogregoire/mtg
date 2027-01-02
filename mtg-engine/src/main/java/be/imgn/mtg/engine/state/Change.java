package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * What a continuous effect does to an object in one layer. Unlike a modification of the model, it contains no amounts
 * or selections, only their values.
 */
@Rule("613.1")
public sealed interface Change {
    /**
     * Returns where the change applies.
     *
     * @return the layer
     */
    Layer layer();

    /**
     * Returns an object after this change.
     *
     * @param view the object before it
     * @return the object after it
     */
    ObjectView apply(ObjectView view);

    private static <T> Set<T> union(Set<? extends T> first, Set<? extends T> second) {
        var all = new LinkedHashSet<T>(first);
        all.addAll(second);
        return all;
    }

    /**
     * It gets the copiable values of another object.
     *
     * @param values the copiable values
     */
    @Rule("707.2")
    record Copy(Characteristics values) implements Change {
        public Copy {
            requireNonNull(values, "values");
        }

        @Override
        public Layer layer() {
            return Layer.COPY;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            return view.copying(values);
        }
    }

    /**
     * It gets another controller.
     *
     * @param controller the controller
     */
    @Rule("613.1b")
    record SetController(PlayerId controller) implements Change {
        public SetController {
            requireNonNull(controller, "controller");
        }

        @Override
        public Layer layer() {
            return Layer.CONTROL;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            return view.controlledBy(controller);
        }
    }

    /**
     * It gains types, and keeps those it has.
     *
     * @param types the added types
     */
    @Rule("205.1b")
    record AddTypes(TypeLine types) implements Change {
        public AddTypes {
            requireNonNull(types, "types");
        }

        @Override
        public Layer layer() {
            return Layer.TYPE;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var old = view.characteristics().types();
            return view.with(view.characteristics()
                    .withTypes(new TypeLine(
                            union(old.supertypes(), types.supertypes()),
                            union(old.cardTypes(), types.cardTypes()),
                            union(old.subtypes(), types.subtypes()))));
        }
    }

    /**
     * It gets other card types. An instant or sorcery stays one, and the subtypes that still belong to one of its card
     * types stay, unless new subtypes of the same kind replace them.
     *
     * @param types the new types
     */
    @Rule("205.1a")
    record SetTypes(TypeLine types) implements Change {
        private static final Set<CardType> RETAINED = Set.of(CardType.INSTANT, CardType.SORCERY);

        public SetTypes {
            requireNonNull(types, "types");
        }

        @Override
        public Layer layer() {
            return Layer.TYPE;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var old = view.characteristics().types();
            var cardTypes = union(retained(old.cardTypes()), types.cardTypes());
            var subtypes = new LinkedHashSet<Subtype>();
            for (var subtype : old.subtypes()) {
                if (subtype.cardTypes().stream().anyMatch(cardTypes::contains) && !isReplaced(subtype)) {
                    subtypes.add(subtype);
                }
            }
            subtypes.addAll(types.subtypes());
            return view.with(view.characteristics()
                    .withTypes(new TypeLine(union(old.supertypes(), types.supertypes()), cardTypes, subtypes)));
        }

        private static Set<CardType> retained(Set<CardType> cardTypes) {
            return cardTypes.stream().filter(RETAINED::contains).collect(Collectors.toSet());
        }

        private boolean isReplaced(Subtype subtype) {
            return types.subtypes().stream().anyMatch(added -> added.getClass() == subtype.getClass());
        }
    }

    /**
     * It is still of subtypes: it has those that correspond to one of its card types, besides all that it has.
     *
     * @param subtypes the subtypes
     */
    @Rule({"205.1b", "205.3d"})
    record AddSubtypes(Set<Subtype> subtypes) implements Change {
        public AddSubtypes {
            subtypes = setCopy(subtypes);
        }

        @Override
        public Layer layer() {
            return Layer.TYPE;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var old = view.characteristics().types();
            var all = new LinkedHashSet<>(old.subtypes());
            subtypes.stream()
                    .filter(subtype -> subtype.cardTypes().stream().anyMatch(old.cardTypes()::contains))
                    .forEach(all::add);
            return view.with(view.characteristics().withTypes(new TypeLine(old.supertypes(), old.cardTypes(), all)));
        }
    }

    /**
     * It gets the creature types of another object, if it can have creature types.
     *
     * @param types the creature types
     * @param keepsOthers whether it keeps its own creature types
     */
    @Rule({"205.1a", "205.1b", "205.3d"})
    record SetCreatureTypes(Set<Subtype> types, boolean keepsOthers) implements Change {
        public SetCreatureTypes {
            types = setCopy(types);
        }

        /**
         * Returns the same change for an object that keeps its own creature types.
         *
         * @return the change
         */
        @Rule("205.1b")
        public SetCreatureTypes keepingOthers() {
            return new SetCreatureTypes(types, true);
        }

        @Override
        public Layer layer() {
            return Layer.TYPE;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var old = view.characteristics().types();
            var all = new LinkedHashSet<Subtype>();
            for (var subtype : old.subtypes()) {
                if (keepsOthers || !(subtype instanceof CreatureType)) {
                    all.add(subtype);
                }
            }
            types.stream()
                    .filter(subtype -> subtype.cardTypes().stream().anyMatch(old.cardTypes()::contains))
                    .forEach(all::add);
            return view.with(view.characteristics().withTypes(new TypeLine(old.supertypes(), old.cardTypes(), all)));
        }
    }

    /**
     * A land gets other land types. It loses the abilities that it did not get from other effects, which apply later.
     *
     * @param types the new basic land types
     */
    @Rule("305.7")
    record SetBasicLandTypes(Set<LandType> types) implements Change {
        public SetBasicLandTypes {
            types = setCopy(types);
        }

        @Override
        public Layer layer() {
            return Layer.TYPE;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            if (!characteristics.is(CardType.LAND)) {
                return view;
            }
            var old = characteristics.types();
            var subtypes = new LinkedHashSet<Subtype>();
            for (var subtype : old.subtypes()) {
                if (!(subtype instanceof LandType)) {
                    subtypes.add(subtype);
                }
            }
            subtypes.addAll(types);
            return view.with(characteristics
                    .withTypes(new TypeLine(old.supertypes(), old.cardTypes(), subtypes))
                    .withAbilities(List.of()));
        }
    }

    /**
     * It gains colors, and keeps those it has.
     *
     * @param colors the added colors
     */
    @Rule("613.1e")
    record AddColors(Set<Color> colors) implements Change {
        public AddColors {
            colors = setCopy(colors);
        }

        @Override
        public Layer layer() {
            return Layer.COLOR;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            return view.with(characteristics.withColors(union(characteristics.colors(), colors)));
        }
    }

    /**
     * It gets other colors, or becomes colorless.
     *
     * @param colors the new colors
     */
    @Rule("613.1e")
    record SetColors(Set<Color> colors) implements Change {
        public SetColors {
            colors = setCopy(colors);
        }

        @Override
        public Layer layer() {
            return Layer.COLOR;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            return view.with(view.characteristics().withColors(colors));
        }
    }

    /**
     * It gains an ability.
     *
     * @param ability the ability, with the timestamp of the effect
     */
    @Rule({"613.1f", "113.10"})
    record GainAbility(HeldAbility ability) implements Change {
        public GainAbility {
            requireNonNull(ability, "ability");
        }

        @Override
        public Layer layer() {
            return Layer.ABILITY;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var abilities = new ArrayList<>(view.characteristics().abilities());
            abilities.add(ability);
            return view.with(view.characteristics().withAbilities(abilities));
        }
    }

    /**
     * It loses every instance of an ability.
     *
     * @param ability the ability
     */
    @Rule({"613.1f", "113.10b"})
    record LoseAbility(WrittenAbility ability) implements Change {
        public LoseAbility {
            requireNonNull(ability, "ability");
        }

        @Override
        public Layer layer() {
            return Layer.ABILITY;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            return view.with(characteristics.withAbilities(characteristics.abilities().stream()
                    .filter(held -> !held.written().equals(ability))
                    .toList()));
        }
    }

    /** It loses all its abilities. */
    @Rule({"613.1f", "113.10"})
    record LoseAllAbilities() implements Change {
        @Override
        public Layer layer() {
            return Layer.ABILITY;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            return view.with(view.characteristics().withAbilities(List.of()));
        }
    }

    /**
     * It gets a base power and toughness.
     *
     * @param layer the sublayer, which is another one for characteristic-defining abilities
     * @param power the power
     * @param toughness the toughness
     */
    @Rule({"613.4a", "613.4b"})
    record SetPowerToughness(Layer layer, int power, int toughness) implements Change {
        public SetPowerToughness {
            requireNonNull(layer, "layer");
        }

        @Override
        public ObjectView apply(ObjectView view) {
            return view.with(
                    view.characteristics().withPowerToughness(OptionalInt.of(power), OptionalInt.of(toughness)));
        }
    }

    /**
     * It gets a base power.
     *
     * @param layer the sublayer, which is another one for characteristic-defining abilities
     * @param power the power
     */
    @Rule({"613.4a", "613.4b"})
    record SetPower(Layer layer, int power) implements Change {
        public SetPower {
            requireNonNull(layer, "layer");
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            return view.with(characteristics.withPowerToughness(OptionalInt.of(power), characteristics.toughness()));
        }
    }

    /**
     * It gets more or less power and toughness.
     *
     * @param power what is added to its power
     * @param toughness what is added to its toughness
     */
    @Rule({"613.4c", "208.5"})
    record AddPowerToughness(int power, int toughness) implements Change {
        @Override
        public Layer layer() {
            return Layer.MODIFY_POWER_TOUGHNESS;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            return view.with(characteristics.withPowerToughness(
                    OptionalInt.of(characteristics.power().orElse(0) + power),
                    OptionalInt.of(characteristics.toughness().orElse(0) + toughness)));
        }
    }

    /** Its power and toughness are switched. */
    @Rule("613.4d")
    record SwitchPowerToughness() implements Change {
        @Override
        public Layer layer() {
            return Layer.SWITCH_POWER_TOUGHNESS;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            var newPower = characteristics.toughness();
            var newToughness = characteristics.power();
            return view.with(characteristics.withPowerToughness(newPower, newToughness));
        }
    }

    /**
     * Replaces a word in the text.
     *
     * @param from the word, which is a color or a basic land type
     * @param to the word that replaces it
     */
    @Rule({"612.1", "612.2", "613.1c"})
    record ReplaceWord(Object from, Object to) implements Change {
        public ReplaceWord {
            requireNonNull(from, "from");
            requireNonNull(to, "to");
        }

        @Override
        public Layer layer() {
            return Layer.TEXT;
        }

        @Override
        public ObjectView apply(ObjectView view) {
            var characteristics = view.characteristics();
            var text = new TextChange(from, to);
            return view.with(characteristics
                    .withTypes(text.apply(characteristics.types()))
                    .withAbilities(characteristics.abilities().stream()
                            .map(held -> new HeldAbility(text.apply(held.written()), held.since()))
                            .toList()));
        }
    }
}
