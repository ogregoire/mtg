package be.imgn.mtg.oracle.mana;

import static be.imgn.gaia.core.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Amount;
import java.util.List;

/** Which mana a player adds, as the card prints it. */
@Rule({"106.1", "106.4"})
public sealed interface ProducedMana {
    /** What mana "in any combination" is made of: colors, or the printed symbols. */
    sealed interface CombinationOf permits Symbols, AnyColor {}

    /**
     * The mana of printed symbols, as in "{G}{G}" and "{G}{U}".
     *
     * @param symbols the symbols, in the order of the card
     */
    @Rule("107.4a")
    record Symbols(List<ManaType> symbols) implements ProducedMana, CombinationOf {
        public Symbols {
            symbols = List.copyOf(symbols);
            checkArgument(!symbols.isEmpty(), "mana needs a symbol");
        }
    }

    /**
     * One of several groups of symbols, as in "{B} or {G}" and "{W}{W}, {W}{U}, or {U}{U}".
     *
     * @param options the groups, in the order of the card
     */
    record OneOf(List<Symbols> options) implements ProducedMana {
        public OneOf {
            options = List.copyOf(options);
            checkArgument(options.size() > 1, "a choice needs several options");
        }
    }

    /**
     * An amount of mana of one color, which the player chooses once for all of it, as in "one mana of any color" and
     * "two mana of any one color".
     *
     * @param amount how much mana
     */
    @Rule("106.1a")
    record AnyOneColor(Amount amount) implements ProducedMana {
        public AnyOneColor {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * An amount of mana for which the player chooses each one, as in "two mana in any combination of colors" and "two
     * mana in any combination of {R} and/or {G}".
     *
     * @param amount how much mana
     * @param of what each mana is chosen from
     */
    @Rule("106.1a")
    record AnyCombination(Amount amount, CombinationOf of) implements ProducedMana {
        public AnyCombination {
            requireNonNull(amount, "amount");
            requireNonNull(of, "of");
        }
    }

    /**
     * An amount of mana of one color among those that permanents could produce, as in "one mana of any color that a
     * land an opponent controls could produce".
     *
     * @param amount how much mana
     * @param permanents the permanents
     */
    @Rule("106.7")
    record AnyColorProducibleBy(Amount amount, ObjectFilter permanents) implements ProducedMana {
        public AnyColorProducibleBy {
            requireNonNull(amount, "amount");
            requireNonNull(permanents, "permanents");
        }
    }

    /**
     * An amount of mana of a color that is known, as in "one mana of the chosen color".
     *
     * @param amount how much mana
     * @param color the color
     */
    @Rule("106.1a")
    record OfColor(Amount amount, ColorChoice color) implements ProducedMana {
        public OfColor {
            requireNonNull(amount, "amount");
            requireNonNull(color, "color");
        }
    }

    /**
     * An amount of mana, each of a color that the player chooses and that is not the color of another, as in "two mana
     * of different colors".
     *
     * @param amount how much mana
     */
    @Rule("106.1a")
    record DifferentColors(Amount amount) implements ProducedMana {
        public DifferentColors {
            requireNonNull(amount, "amount");
        }
    }

    /**
     * An amount of mana of one type among those that permanents could produce, as in "one mana of any type that a land
     * you control could produce". Colorless is a type.
     *
     * @param amount how much mana
     * @param permanents the permanents
     */
    @Rule({"106.1b", "106.7"})
    record AnyTypeProducibleBy(Amount amount, ObjectFilter permanents) implements ProducedMana {
        public AnyTypeProducibleBy {
            requireNonNull(amount, "amount");
            requireNonNull(permanents, "permanents");
        }
    }

    /**
     * An amount of mana of one type among those that a permanent just produced, as in "one mana of any type that land
     * produced".
     *
     * @param amount how much mana
     * @param permanent the permanent
     */
    @Rule({"106.1b", "106.6a"})
    record AnyTypeProducedBy(Amount amount, Selection.OfObjects permanent) implements ProducedMana {
        public AnyTypeProducedBy {
            requireNonNull(amount, "amount");
            requireNonNull(permanent, "permanent");
        }
    }

    /**
     * Mana as many times as something is counted, as in "{G} for each creature you control".
     *
     * @param count how many times
     * @param mana the mana each time
     */
    @Rule("106.4")
    record ForEach(Amount count, ProducedMana mana) implements ProducedMana {
        public ForEach {
            requireNonNull(count, "count");
            requireNonNull(mana, "mana");
        }
    }

    /**
     * An amount of the printed mana, as in "an amount of {G} equal to this creature's power".
     *
     * @param amount how many times the mana is added
     * @param mana the printed symbols
     */
    @Rule({"106.4", "608.2h"})
    record AmountOf(Amount amount, Symbols mana) implements ProducedMana {
        public AmountOf {
            requireNonNull(amount, "amount");
            requireNonNull(mana, "mana");
        }
    }

    /** Any of the five colors, as in "any combination of colors". */
    @Rule("105.1")
    record AnyColor() implements CombinationOf {}
}
