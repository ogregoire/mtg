package be.imgn.mtg.rules;

import be.imgn.gaia.core.collect.Maps;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** One version of the Comprehensive Rules. */
public final class ComprehensiveRules {
    private static final Pattern EFFECTIVE =
            Pattern.compile("These rules are effective as of (\\p{Alpha}+ \\d{1,2}, \\d{4})\\.");
    private static final Pattern NUMBERED = Pattern.compile("(\\d(?:\\d{2}(?:\\.\\d+[a-z]{0,2})?)?)\\.? (\\S.*)");
    private static final String FIRST_SECTION = "1. Game Concepts";

    private final LocalDate effectiveDate;
    private final Map<String, RuleText> rules;
    private final List<GlossaryEntry> glossary;

    private ComprehensiveRules(LocalDate effectiveDate, Map<String, RuleText> rules, List<GlossaryEntry> glossary) {
        this.effectiveDate = effectiveDate;
        this.rules = rules;
        this.glossary = glossary;
    }

    /**
     * Reads the TXT version of the rules.
     *
     * @param document the whole document
     * @return the rules
     * @throws IllegalArgumentException if the document does not have the expected structure
     */
    public static ComprehensiveRules parse(String document) {
        var text = document.startsWith("\uFEFF") ? document.substring(1) : document;
        var lines = text.lines().map(String::stripTrailing).toList();
        // The table of contents, at the start, has the same titles.
        var start = lines.lastIndexOf(FIRST_SECTION);
        var glossaryStart = lines.lastIndexOf("Glossary");
        var end = lines.lastIndexOf("Credits");
        if (start < 0 || glossaryStart < start || end < glossaryStart) {
            throw new IllegalArgumentException("This document does not have the structure of the Comprehensive Rules");
        }
        return new ComprehensiveRules(
                parseEffectiveDate(text),
                parseRules(lines.subList(start, glossaryStart)),
                parseGlossary(lines.subList(glossaryStart + 1, end)));
    }

    /**
     * Returns since when the rules are effective.
     *
     * @return the date stated in the document
     */
    public LocalDate effectiveDate() {
        return effectiveDate;
    }

    private static LocalDate parseEffectiveDate(String text) {
        var matcher = EFFECTIVE.matcher(text);
        if (!matcher.find()) {
            throw new IllegalArgumentException("This document does not state since when the rules are effective");
        }
        return LocalDate.parse(matcher.group(1), DateTimeFormatter.ofPattern("MMMM d, uuuu", Locale.ENGLISH));
    }

    private static Map<String, RuleText> parseRules(List<String> lines) {
        var texts = new LinkedHashMap<String, StringBuilder>();
        var current = new StringBuilder();
        for (var line : lines) {
            var numbered = NUMBERED.matcher(line);
            if (numbered.matches()) {
                current = new StringBuilder(numbered.group(2));
                if (texts.put(numbered.group(1), current) != null) {
                    throw new IllegalArgumentException("There are two rules " + numbered.group(1));
                }
            } else if (!line.isBlank()) {
                // An example, or another paragraph of the rule.
                current.append('\n').append(line.strip());
            }
        }
        return texts.entrySet().stream()
                .collect(Maps.toMap(
                        Map.Entry::getKey,
                        entry -> new RuleText(entry.getKey(), entry.getValue().toString())));
    }

    private static List<GlossaryEntry> parseGlossary(List<String> lines) {
        var entries = new ArrayList<GlossaryEntry>();
        var paragraph = new ArrayList<String>();
        for (var line : lines) {
            if (!line.isBlank()) {
                paragraph.add(line.strip());
            } else if (!paragraph.isEmpty()) {
                entries.add(entry(paragraph));
                paragraph.clear();
            }
        }
        if (!paragraph.isEmpty()) {
            entries.add(entry(paragraph));
        }
        return List.copyOf(entries);
    }

    private static GlossaryEntry entry(List<String> paragraph) {
        return new GlossaryEntry(paragraph.getFirst(), String.join("\n", paragraph.subList(1, paragraph.size())));
    }

    /**
     * Returns an entry.
     *
     * @param number its number, such as {@code 704.5a}
     * @return the entry, if there is one with this number
     */
    public Optional<RuleText> rule(String number) {
        return Optional.ofNullable(rules.get(number));
    }

    /**
     * Returns an entry and everything under it, in the order of the document.
     *
     * @param number its number, such as {@code 704}
     * @return the entries, none if there is no entry with this number
     */
    public List<RuleText> withSubrules(String number) {
        return rules.values().stream().filter(rule -> rule.isWithin(number)).toList();
    }

    /**
     * Finds the entries whose number and text contain a text, whatever its case and the shape of its quotes.
     *
     * @param text the text to find
     * @return the entries, in the order of the document
     */
    public List<RuleText> searchRules(String text) {
        var wanted = normalize(text);
        return rules.values().stream()
                .filter(rule -> normalize(rule.toString()).contains(wanted))
                .toList();
    }

    /**
     * Finds the entries of the glossary that contain a text, whatever its case and the shape of its quotes.
     *
     * @param text the text to find
     * @return the entries, in the order of the document
     */
    public List<GlossaryEntry> searchGlossary(String text) {
        var wanted = normalize(text);
        return glossary.stream()
                .filter(entry -> normalize(entry.toString()).contains(wanted))
                .toList();
    }

    private static String normalize(String text) {
        return text.replace('\u2019', '\'')
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .toLowerCase(Locale.ROOT);
    }
}
