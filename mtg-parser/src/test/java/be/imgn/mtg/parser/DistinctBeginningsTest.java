package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.labs.parse.Parser;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Checks that the alternatives of a choice begin with different words. Two alternatives that begin with the same word
 * make the parser read that word once for each of them: the word must be read once, before a choice among what follows
 * it.
 *
 * <p>The check sees the literal text that an alternative begins with. It does not see an alternative that begins with
 * something else than a literal text, such as a number that is read character by character, and it does not see two
 * alternatives that begin with the same parser of such a kind.
 */
class DistinctBeginningsTest {
    private static final List<Class<?>> GRAMMAR = List.of(
            AbilityWords.class,
            Activations.class,
            Amounts.class,
            CardClauses.class,
            CardParser.class,
            Changes.class,
            Clauses.class,
            Conditions.class,
            Costs.class,
            Counters.class,
            DamageClauses.class,
            Events.class,
            Keywords.class,
            Lists.class,
            ManaClauses.class,
            Nouns.class,
            Paragraphs.class,
            Processes.class,
            References.class,
            SelfReferences.class,
            Statics.class,
            Symbols.class,
            TokenTexts.class,
            Types.class,
            Wording.class,
            Words.class);

    /**
     * The choices that still have alternatives with the same first word, and those words in lower case. Nothing may be
     * added here: a new choice reads the common word first. An entry is removed when its choice is reworked, and the
     * test fails until it is.
     */
    private static final Map<String, Set<String>> KNOWN = Map.ofEntries(
            // Names in lists of names: "Descend 4" and "Descend 8", "Time Lords" and "Time Lord", "Will of the
            // council".
            known("AbilityWords.PREFIX", "descend"),
            known("Types.SUBTYPE_NOUN", "time"),
            known("Paragraphs.SPELL", "will"),
            known("Paragraphs.PERMANENT", "will spell"),
            // A cost before a colon and an instruction begin with the same verbs, and so do "Equip" and a static
            // ability
            // about equip costs; "Choose one" begins the modes, and "choose" an instruction.
            known("Paragraphs.OF_SPELL", "discard exile pay remove sacrifice tap this ~"),
            known("Paragraphs.OF_PERMANENT", "equip"),
            known("Activations.INSTRUCTIONS", "choose"),
            // The instructions of Clauses are still one choice among whole clauses. Several clauses begin with the same
            // verb, and the clauses about objects and about players begin with the same determiners.
            known(
                    "Clauses.SIMPLE",
                    "all choose each exile it its prevent put reveal sacrifice target that the up x you"),
            known("Clauses.MAY", "all each its prevent put reveal sacrifice target that the x you"),
            known("Clauses.EFFECTS", "all discard each exile if its remove sacrifice tap target that the you"),
            known("Clauses.CLAUSE", "you"),
            known("Clauses.SENTENCE", "you"),
            known("Clauses.OUTCOME", "that"),
            known("Clauses.OTHER_RECIPIENT", "each gain gains"),
            known(
                    "Clauses.PLAYER_CLAUSE",
                    "0 1 2 3 4 5 6 7 8 9 x an one two three four five six seven eight nine ten puts {"),
            known("Clauses.PUT", "up"),
            known("Clauses.EXILED", "up"),
            known("Clauses.PUTS", "a"),
            known("Clauses.RETURNED", "this"),
            known("Clauses.COPY_CARD", "the"),
            known("Clauses.OBJECT_CLAUSE", "protection"),
            known("Processes.IF_FLIPPED", "this ~"),
            // An event and a state can follow "When", and both can be about the same things.
            known("Events.TRIGGER", "this a an you ~"),
            // Players and objects can follow the same determiner: "each other player" and "each other creature".
            known("References.RECIPIENT", "other spell"),
            // A static ability can be about objects, about players, or about something else that the same word begins.
            known("Statics.OTHER_EFFECT", "each"),
            known("Statics.SENTENCE", "all each this"),
            known("Statics.STATIC", "all each a this you"));

    /** The choices of which two alternatives begin with a description of objects, whatever its first word is. */
    private static final Set<String> AFTER_A_DESCRIPTION = Set.of("Statics.SENTENCE", "Statics.STATIC");

    @Test
    void alternativesBeginWithDifferentWords() throws Exception {
        var found = shared();
        var unexpected = new ArrayList<String>();
        found.forEach((owner, words) -> {
            var known = KNOWN.getOrDefault(owner, Set.of());
            for (var word : words) {
                if (!known.contains(word.toLowerCase(Locale.ROOT))
                        && !(AFTER_A_DESCRIPTION.contains(owner) && isDescription(word))) {
                    unexpected.add(owner + ": " + word);
                }
            }
        });

        assertThat(unexpected).isEmpty();
    }

    @Test
    void knownChoicesStillShareTheirWords() throws Exception {
        var found = shared();
        var stale = new ArrayList<String>();
        KNOWN.forEach((owner, words) -> {
            for (var word : words) {
                if (found.getOrDefault(owner, Set.of()).stream()
                        .noneMatch(shared -> shared.toLowerCase(Locale.ROOT).equals(word))) {
                    stale.add(owner + ": " + word);
                }
            }
        });

        assertThat(stale).isEmpty();
    }

    /** A test of the test: the choice that the rework removed would be found. */
    @Test
    void findsAlternativesWithTheSameFirstWord() throws Exception {
        assertThat(shared(List.of(Defective.class))).containsEntry("Defective.COMBAT", Set.of("can't"));
        assertThat(shared(List.of(Sound.class))).isEmpty();
    }

    private static Map.Entry<String, Set<String>> known(String owner, String words) {
        return Map.entry(owner, Set.of(words.split(" ")));
    }

    private static boolean isDescription(String word) {
        try {
            return firstWords(GrammarWalk.beginnings(Nouns.NOUN)).stream().anyMatch(word::equalsIgnoreCase);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Set<String>> shared() throws ReflectiveOperationException {
        return shared(GRAMMAR);
    }

    /** Returns, for each constant with such a choice, the first words that two of its alternatives have in common. */
    private static Map<String, Set<String>> shared(List<Class<?>> grammar) throws ReflectiveOperationException {
        var shared = new TreeMap<String, Set<String>>();
        for (var choice : GrammarWalk.choices(grammar)) {
            var seen = new TreeSet<String>();
            for (var alternative : choice.alternatives()) {
                for (var word : firstWords(alternative)) {
                    if (!seen.add(word)) {
                        shared.computeIfAbsent(choice.owner(), _ -> new TreeSet<>())
                                .add(word);
                    }
                }
            }
        }
        return shared;
    }

    /** Returns the first words of texts. */
    private static Set<String> firstWords(Set<String> texts) {
        var words = new TreeSet<String>();
        for (var text : texts) {
            int space = text.indexOf(' ');
            words.add(space < 0 ? text : text.substring(0, space));
        }
        return words;
    }

    /** The defect: three alternatives that read "can't be blocked" again. */
    static final class Defective {
        static final Parser<String> COMBAT = Parser.anyOf(
                Words.phrase("can't be blocked except by"),
                Words.phrase("can't be blocked by"),
                Words.phrase("can't be blocked"));
    }

    /** The same words, read once. */
    static final class Sound {
        static final Parser<String> COMBAT = Words.phrase("can't be blocked")
                .optionallyFollowedBy(
                        Parser.anyOf(Words.phrase("except by"), Words.phrase("by")),
                        (blocked, by) -> blocked + " " + by);
    }
}
