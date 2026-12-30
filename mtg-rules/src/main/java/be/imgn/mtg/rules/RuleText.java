package be.imgn.mtg.rules;

/**
 * A numbered entry of the Comprehensive Rules: a section, a heading, a rule or a subrule.
 *
 * @param number its number without a final period, such as {@code 7}, {@code 704}, {@code 704.5} or {@code 704.5a}
 * @param text its text without the number, followed by its examples, if any, on lines of their own
 */
public record RuleText(String number, String text) {
    /**
     * Returns whether this entry is another one, or is under it: {@code 704.5a} is under {@code 704.5}, {@code 704} and
     * {@code 7}.
     *
     * @param ancestor the number of the other entry
     * @return whether it is part of the other entry
     */
    boolean isWithin(String ancestor) {
        if (!number.startsWith(ancestor)) {
            return false;
        }
        var rest = number.substring(ancestor.length());
        if (rest.isEmpty() || (ancestor.length() == 1 && number.length() > 1)) {
            return true;
        }
        // A rule contains its lettered subrules, but not the rules whose number merely starts with its own.
        return ancestor.contains(".") ? Character.isLetter(rest.charAt(0)) : rest.startsWith(".");
    }

    @Override
    public String toString() {
        return number + " " + text;
    }
}
