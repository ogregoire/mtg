package be.imgn.mtg.oracle.effect;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import java.util.Set;

/** A change to the characteristics or the controller of an object. */
@Rule("613.1")
public sealed interface Modification {
    /**
     * It becomes a copy of an object.
     *
     * @param original what it copies
     */
    @Rule({"613.2a", "707.2"})
    record BecomeCopy(Selection.OfObjects original) implements Modification {
        public BecomeCopy {
            requireNonNull(original, "original");
        }
    }

    /**
     * A player gains control of it.
     *
     * @param player the new controller
     */
    @Rule("613.1b")
    record ChangeController(Selection.OfPlayers player) implements Modification {
        public ChangeController {
            requireNonNull(player, "player");
        }
    }

    /**
     * It gains types, in addition to its other types.
     *
     * @param types the added types
     */
    @Rule({"613.1d", "205.1b"})
    record AddTypes(TypeLine types) implements Modification {
        public AddTypes {
            requireNonNull(types, "types");
        }
    }

    /**
     * It has these types, and loses its other card types and subtypes.
     *
     * @param types the new types
     */
    @Rule({"613.1d", "205.1a"})
    record SetTypes(TypeLine types) implements Modification {
        public SetTypes {
            requireNonNull(types, "types");
        }
    }

    /**
     * It has these basic land types instead of its land types.
     *
     * @param types the new land types
     */
    @Rule({"613.1d", "305.7"})
    record SetBasicLandTypes(Set<LandType> types) implements Modification {
        public SetBasicLandTypes {
            types = setCopy(types);
        }
    }

    /**
     * It gains colors, in addition to its other colors.
     *
     * @param colors the added colors
     */
    @Rule({"613.1e", "105.3"})
    record AddColors(Set<Color> colors) implements Modification {
        public AddColors {
            colors = setCopy(colors);
        }
    }

    /**
     * It has these colors, or none, instead of its other colors.
     *
     * @param colors the new colors
     */
    @Rule({"613.1e", "105.3"})
    record SetColors(Set<Color> colors) implements Modification {
        public SetColors {
            colors = setCopy(colors);
        }
    }

    /**
     * It gains an ability.
     *
     * @param ability the ability
     */
    @Rule({"613.1f", "113.10a"})
    record GainAbility(WrittenAbility ability) implements Modification {
        public GainAbility {
            requireNonNull(ability, "ability");
        }
    }

    /**
     * It loses a keyword ability.
     *
     * @param keyword the keyword
     */
    @Rule({"613.1f", "113.10b"})
    record LoseKeyword(KeywordAbility.Simple keyword) implements Modification {
        public LoseKeyword {
            requireNonNull(keyword, "keyword");
        }
    }

    /** It loses all its abilities. */
    @Rule({"613.1f", "113.10b"})
    record LoseAllAbilities() implements Modification {}

    /**
     * It has this base power and toughness.
     *
     * @param power the power
     * @param toughness the toughness
     */
    @Rule("613.4b")
    record SetPowerToughness(Amount power, Amount toughness) implements Modification {
        public SetPowerToughness {
            requireNonNull(power, "power");
            requireNonNull(toughness, "toughness");
        }
    }

    /**
     * It gets more or less power and toughness, as in "gets +1/+1 for each Forest you control".
     *
     * @param power what is added to power, each time
     * @param toughness what is added to toughness, each time
     * @param times how many times, which is one unless the text says "for each"
     */
    @Rule("613.4c")
    record AddPowerToughness(Amount power, Amount toughness, Amount times) implements Modification {
        public AddPowerToughness {
            requireNonNull(power, "power");
            requireNonNull(toughness, "toughness");
            requireNonNull(times, "times");
        }

        /**
         * It gets more or less power and toughness, once.
         *
         * @param power what is added to power
         * @param toughness what is added to toughness
         */
        public AddPowerToughness(Amount power, Amount toughness) {
            this(power, toughness, Amount.of(1));
        }
    }

    /** Its power and toughness are switched. */
    @Rule("613.4d")
    record SwitchPowerToughness() implements Modification {}

    /** Is only the color that a player chose. */
    @Rule({"105.3", "607.2d", "613.1e"})
    record SetChosenColor() implements Modification {}

    /**
     * Has a certain base power.
     *
     * @param power the power
     */
    @Rule("613.4b")
    record SetPower(Amount power) implements Modification {
        public SetPower {
            requireNonNull(power, "power");
        }
    }

    /** Every instance of the chosen word in the text becomes the other chosen word. */
    @Rule({"612.1", "613.1c"})
    record ReplaceChosenWord() implements Modification {}
}
