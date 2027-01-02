package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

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
 * <p>The check sees the literal text that an alternative begins with, and the parser that it begins with: two
 * alternatives that begin with the same parser, such as a description of objects before two different verbs, read what
 * it reads twice. It does not see an alternative that begins with something else than a literal text, such as a number
 * that is read character by character, unless another alternative begins with the very same parser; two different
 * parsers that read the same words without a literal text are not seen.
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
            // One word with two readings: "Will of the council" is an ability word and Will is a planeswalker type
            // that can begin a description, and "spell mastery" is an ability word and "spell" is a noun.
            known("Paragraphs.SPELL", "will"),
            known("Paragraphs.PERMANENT", "will spell"),
            // A cost before a colon and an instruction begin with the same verbs and are two grammars with two models:
            // a cost is not an effect. "This spell can't be countered" is a static ability, and "this creature deals"
            // begins an instruction.
            known("Paragraphs.OF_SPELL", "discard exile pay remove sacrifice tap this ~"),
            // "Choose one —" begins the modes, and "choose" an instruction, four choices below the instructions.
            known("Activations.INSTRUCTIONS", "choose"),
            // Instructions of several sentences, "You may pay …. If you do, …" and "Sacrifice …. If you can't, …",
            // begin with a sentence that is also an instruction on its own, or with a cost; "If" begins a condition
            // on the sentences before it, and a sentence.
            known("Clauses.EFFECTS", "discard exile if remove sacrifice tap you"),
            // "exile all other cards revealed this way" and "exile all other creatures": the description of objects
            // reads "other" itself.
            known("Clauses.EXILE", "other"),
            // An event and a state can follow "When", and both can be about the same things.
            known("Events.TRIGGER", "this a an you ~"),
            // A static ability can be about permanents, about spells, or about each object of a group on its own, and
            // these begin with the same determiner and then with two descriptions, of permanents and of spells.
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

    /** No two alternatives of a choice begin with the very same parser, which would then read its text twice. */
    @Test
    void alternativesBeginWithDifferentParsers() throws Exception {
        var same = new ArrayList<String>();
        for (var choice : GrammarWalk.choices(GRAMMAR)) {
            for (var parser : choice.sameBeginnings()) {
                same.add(choice.owner() + ": " + parser);
            }
        }

        assertThat(same).isEmpty();
    }

    /** A test of the test: two alternatives that begin with the same parser without a literal text are found. */
    @Test
    void findsAlternativesWithTheSameFirstParser() throws Exception {
        assertThat(GrammarWalk.choices(List.of(Repeating.class)))
                .extracting(GrammarWalk.Choice::owner, GrammarWalk.Choice::sameBeginnings)
                .containsExactlyInAnyOrder(
                        tuple("Repeating.AFTER", Set.of("Repeating.NAME")),
                        tuple("Repeating.PAIR", Set.of("Repeating.NAME")),
                        tuple("Repeating.ONCE", Set.of()));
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

    /** The defect without a literal text: the same name is read before each of two verbs. */
    static final class Repeating {
        static final Parser<String> NAME = Parser.consecutive(Character::isUpperCase, "a name");

        static final Parser<String> AFTER =
                Parser.anyOf(NAME.followedBy(Words.phrase("attacks")), NAME.followedBy(Words.phrase("blocks")));

        static final Parser<String> PAIR = Parser.anyOf(
                Parser.sequence(NAME, Words.phrase("attacks"), (name, verb) -> name + " " + verb),
                NAME.map(name -> name + "!").followedBy(Words.phrase("blocks")));

        static final Parser<String> ONCE =
                NAME.followedBy(Parser.anyOf(Words.phrase("attacks"), Words.phrase("blocks")));
    }

    /** The same words, read once. */
    static final class Sound {
        static final Parser<String> COMBAT = Words.phrase("can't be blocked")
                .optionallyFollowedBy(
                        Parser.anyOf(Words.phrase("except by"), Words.phrase("by")),
                        (blocked, by) -> blocked + " " + by);
    }
}
