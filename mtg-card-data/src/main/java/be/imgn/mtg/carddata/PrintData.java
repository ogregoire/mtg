package be.imgn.mtg.carddata;

import be.imgn.json.bind.JsonRecord;
import java.util.Comparator;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * One physical version of a card in a set, in one finish. A card is printed several times: in several sets, sometimes
 * several times in a set as the basic lands are, and in several finishes.
 *
 * @param scryfallId the identifier that Scryfall gives to the card of this set and number
 * @param finish the finish, which completes the identity
 * @param set the code of the set, in lower case
 * @param collectorNumber the collector number, which is not always a number: {@code 12★}, {@code S3}
 * @param oracleId the identifier of the card, the same for all its prints
 * @param name the full name of the card
 * @param typeLine the type line of the card, or of its first face
 * @param rarity the rarity in this set
 * @param booster whether this print is found in the boosters of its set
 * @param borderColor the colour of the border, in the words of Scryfall
 */
@JsonRecord
public record PrintData(
        UUID scryfallId,
        Finish finish,
        String set,
        String collectorNumber,
        UUID oracleId,
        String name,
        String typeLine,
        Rarity rarity,
        boolean booster,
        String borderColor) {
    /**
     * The order of a list of prints: by set, by collector number as a collector sorts them, then the normal finish
     * first.
     */
    public static final Comparator<PrintData> ORDER = Comparator.comparing(PrintData::set)
            .thenComparingInt(PrintData::number)
            .thenComparing(PrintData::collectorNumber)
            .thenComparing(PrintData::finish);

    private static final Pattern BASIC_LAND = Pattern.compile("^Basic\\b.*\\bLand\\b.*");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    /** The longest number that is read: a longer one does not fit in an integer. */
    private static final int MOST_DIGITS = 9;

    /**
     * Returns the identity of this print.
     *
     * @return the identifier
     */
    public PrintId id() {
        return new PrintId(scryfallId, finish);
    }

    /**
     * Returns whether the card is a basic land, which has a slot of its own in many boosters.
     *
     * @return whether the type line has the supertype basic and the type land
     */
    public boolean isBasicLand() {
        return BASIC_LAND.matcher(typeLine).matches();
    }

    /**
     * Returns the number that the collector number starts with.
     *
     * @return the number, or the largest integer if it starts with something else, as {@code S3} does
     */
    public int number() {
        var digits = DIGITS.matcher(collectorNumber);
        return digits.lookingAt() && digits.group().length() <= MOST_DIGITS
                ? Integer.parseInt(digits.group())
                : Integer.MAX_VALUE;
    }
}
