package be.imgn.mtg.products.definition;

import be.imgn.gaia.core.math.IntFraction;
import be.imgn.mtg.carddata.Finish;
import be.imgn.mtg.carddata.PrintData;
import be.imgn.mtg.carddata.Rarity;
import be.imgn.mtg.products.BoosterProduct;
import be.imgn.mtg.products.PackSlot;
import be.imgn.mtg.products.PackVariant;
import be.imgn.mtg.products.PrintRun;
import be.imgn.mtg.products.PrintSheet;
import be.imgn.mtg.products.Take;
import be.imgn.toml.TomlConfig;
import be.imgn.toml.TomlKey;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A booster as its file defines it: the sheets name the cards by their collector numbers, or by what they have in
 * common.
 *
 * @param code the code of the product
 * @param name the name of the product
 * @param set the code of the set
 * @param foilChance the chance that a pack holds a foil, as a fraction such as {@code 3/14}
 * @param boxSize how many packs a display box holds
 * @param sheets the sheets
 * @param slots the parts of a pack, in the order of the pack
 */
@TomlConfig
public record BoosterDefinition(
        String code,
        String name,
        String set,
        @TomlKey("foil-chance") String foilChance,
        @TomlKey("box-size") int boxSize,
        @TomlKey("sheet") List<Sheet> sheets,
        @TomlKey("slot") List<Slot> slots) {
    public BoosterDefinition {
        sheets = List.copyOf(sheets);
        slots = List.copyOf(slots);
    }

    /**
     * Builds the product from the prints of its set.
     *
     * @param prints all the prints of the set
     * @return the product
     * @throws IllegalArgumentException if the definition names something that does not exist
     */
    public BoosterProduct toProduct(List<PrintData> prints) {
        var inBoosters = prints.stream().filter(PrintData::booster).toList();
        return new BoosterProduct(
                code,
                name,
                set,
                sheets.stream().map(sheet -> sheet.toSheet(inBoosters)).toList(),
                slots.stream().map(Slot::toSlot).toList(),
                fraction(foilChance),
                boxSize);
    }

    /** Reads a fraction such as {@code 3/14}. */
    private static IntFraction fraction(String text) {
        var bar = text.indexOf('/');
        if (bar < 0) {
            throw new IllegalArgumentException("Not a fraction: " + text);
        }
        return IntFraction.of(
                Long.parseLong(text.substring(0, bar).strip()),
                Long.parseLong(text.substring(bar + 1).strip()));
    }

    /**
     * A sheet. With runs, its order is known, and the runs list the collector numbers of its prints. Without runs, it
     * holds every print of the boosters with its finish, its rarity, and that is or is not a basic land.
     *
     * @param name the name
     * @param finish the finish of its prints, in the word of Scryfall
     * @param rarity the rarity of its prints, without runs
     * @param basicLand whether its prints are the basic lands or the other cards, without runs
     * @param copies how many times a print is on the sheet, by collector number, if that is not once
     * @param runs the runs, if the order is known
     */
    public record Sheet(
            String name,
            String finish,
            @Nullable String rarity,
            @TomlKey("basic-land") @Nullable Boolean basicLand,
            @Nullable Map<String, Integer> copies,
            @TomlKey("run") @Nullable List<Run> runs) {
        PrintSheet toSheet(List<PrintData> prints) {
            var mine = prints.stream()
                    .filter(print -> print.finish() == Finish.of(finish))
                    .toList();
            if (runs != null) {
                return new PrintSheet.Sequenced(
                        name, runs.stream().map(run -> run.toRun(mine)).toList());
            }
            if (rarity == null || basicLand == null) {
                throw new IllegalArgumentException("The sheet " + name + " needs runs, or a rarity and basic-land");
            }
            var content = new LinkedHashMap<PrintData, Integer>();
            mine.stream()
                    .filter(print -> print.rarity() == Rarity.of(rarity) && print.isBasicLand() == basicLand)
                    .forEach(print ->
                            content.put(print, copies == null ? 1 : copies.getOrDefault(print.collectorNumber(), 1)));
            return new PrintSheet.Unordered(name, content);
        }
    }

    /**
     * A run.
     *
     * @param name the name
     * @param cards the collector numbers of its prints, in order
     */
    public record Run(String name, List<String> cards) {
        PrintRun toRun(List<PrintData> prints) {
            return new PrintRun(
                    name,
                    cards.stream()
                            .map(number -> prints.stream()
                                    .filter(print -> print.collectorNumber().equals(number))
                                    .findFirst()
                                    .orElseThrow(() -> new IllegalArgumentException(
                                            "The run %s names the unknown print %s".formatted(name, number))))
                            .toList());
        }
    }

    /**
     * A part of a pack.
     *
     * @param name the kind of cards
     * @param foilSheet the sheet of its foils, if it has foils
     * @param foilWeight how often the foil of a pack is of this slot, if it has foils
     * @param variants the ways to fill it
     */
    public record Slot(
            String name,
            @TomlKey("foil-sheet") @Nullable String foilSheet,
            @TomlKey("foil-weight") @Nullable Integer foilWeight,
            @TomlKey("variant") List<Variant> variants) {
        PackSlot toSlot() {
            if ((foilSheet == null) != (foilWeight == null)) {
                throw new IllegalArgumentException("The slot " + name + " needs both foil-sheet and foil-weight");
            }
            var foil = foilSheet == null || foilWeight == null
                    ? Optional.<PackSlot.Foil>empty()
                    : Optional.of(new PackSlot.Foil(foilSheet, foilWeight));
            return new PackSlot(name, variants.stream().map(Variant::toVariant).toList(), foil);
        }
    }

    /**
     * A way to fill a part of a pack.
     *
     * @param weight how often it is used
     * @param takes what the pack takes
     * @param takesWithFoil what it takes instead when the foil of the pack is of this slot, if it has foils
     */
    public record Variant(
            int weight,
            List<Take> takes,
            @TomlKey("takes-with-foil") @Nullable List<Take> takesWithFoil) {
        PackVariant toVariant() {
            return new PackVariant(weight, takes, takesWithFoil == null ? List.of() : takesWithFoil);
        }
    }
}
