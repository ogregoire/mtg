package be.imgn.mtg.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/** Compares the rules that the project cites in two versions of the Comprehensive Rules. */
public final class CitationCheck {
    private CitationCheck() {}

    /**
     * Lists the cited rules that do not exist in the latest version, or whose text changed since another one.
     *
     * @param citations the citations of the project
     * @param checked the version that the citations were last checked against
     * @param latest the latest version
     * @return the problems, by rule
     */
    public static List<Problem> check(List<Citation> citations, ComprehensiveRules checked, ComprehensiveRules latest) {
        var places = new TreeMap<String, List<Citation>>();
        citations.forEach(citation -> places.computeIfAbsent(citation.number(), _ -> new ArrayList<>())
                .add(citation));
        var problems = new ArrayList<Problem>();
        places.forEach((number, cited) -> {
            var before = checked.rule(number).map(RuleText::text).orElse("(no such rule)");
            var after = latest.rule(number).map(RuleText::text);
            if (after.isEmpty()) {
                problems.add(new Problem.Missing(number, before, cited));
            } else if (!after.orElseThrow().equals(before)) {
                problems.add(new Problem.Changed(number, before, after.orElseThrow(), cited));
            }
        });
        return List.copyOf(problems);
    }

    /** A cited rule to review. */
    public sealed interface Problem {
        private static String placesOf(List<Citation> places) {
            return "  Cited in: "
                    + String.join(", ", places.stream().map(Citation::toString).toList());
        }

        /**
         * The rule does not exist in the latest version.
         *
         * @param number its number
         * @param before its text when the citations were last checked
         * @param places where it is cited
         */
        record Missing(String number, String before, List<Citation> places) implements Problem {
            @Override
            public String toString() {
                return number + " does not exist any more.\n  It was: " + before + "\n" + placesOf(places);
            }
        }

        /**
         * The text of the rule changed.
         *
         * @param number its number
         * @param before its text when the citations were last checked
         * @param after its text now
         * @param places where it is cited
         */
        record Changed(String number, String before, String after, List<Citation> places) implements Problem {
            @Override
            public String toString() {
                return number + " changed.\n  Before: " + before + "\n  After: " + after + "\n" + placesOf(places);
            }
        }
    }
}
