package be.imgn.mtg.carddata;

import be.imgn.gaia.core.collect.Sets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * What is printed on one face or part of a card, in the wording of Oracle.
 *
 * @param name the name
 * @param manaCost the mana symbols, or an empty text without a mana cost
 * @param typeLine the type line
 * @param oracleText the rules text, which may be empty
 * @param power the power, if any
 * @param toughness the toughness, if any
 * @param loyalty the loyalty, if any
 * @param defense the defense, if any
 * @param colorIndicator the letters of the colors of the color indicator, or nothing without one
 */
public record FaceData(
        String name,
        String manaCost,
        String typeLine,
        String oracleText,
        @Nullable String power,
        @Nullable String toughness,
        @Nullable String loyalty,
        @Nullable String defense,
        List<String> colorIndicator) {

    public FaceData {
        colorIndicator = List.copyOf(colorIndicator);
    }

    /**
     * Describes how this face differs from an older version of it.
     *
     * @param older the older version
     * @return one text for each difference, with the old and the new value
     */
    List<String> changesSince(FaceData older) {
        var changes = new ArrayList<String>();
        compare(changes, "name", older.name, name);
        compare(changes, "mana cost", older.manaCost, manaCost);
        compare(changes, "type line", older.typeLine, typeLine);
        compare(changes, "oracle text", older.oracleText, oracleText);
        compare(changes, "power", older.power, power);
        compare(changes, "toughness", older.toughness, toughness);
        compare(changes, "loyalty", older.loyalty, loyalty);
        compare(changes, "defense", older.defense, defense);
        // The order of the colors has no meaning.
        if (!Sets.setCopy(older.colorIndicator).equals(Sets.setCopy(colorIndicator))) {
            compare(changes, "color indicator", older.colorIndicator.toString(), colorIndicator.toString());
        }
        return changes;
    }

    private static void compare(List<String> changes, String what, @Nullable String old, @Nullable String current) {
        if (!Objects.equals(old, current)) {
            changes.add("%s: %s -> %s".formatted(what, quote(old), quote(current)));
        }
    }

    private static String quote(@Nullable String value) {
        return value == null ? "none" : "\"" + value + "\"";
    }
}
