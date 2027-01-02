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
 *
 * <p>The same is checked in a sequence: something optional, or something repeated, is not followed by something that
 * begins with the same word. There the check sees the sequences, the optional parts, the repetitions, the choices and
 * the recursive rules of dot-parse; it does not see what follows a parser that a function creates while the text is
 * read, as {@code flatMap} does.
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
            // "Will of the council —" is an ability word, and Will is a planeswalker type that begins a description.
            known("Paragraphs.SPELL", "will"), known("Paragraphs.PERMANENT", "will"));

    /**
     * The places where something optional is still followed by something that begins with the same word, and those
     * words. Nothing may be added here: what follows an optional part begins with another word, or both are one choice
     * after that word. An entry is removed when its place is reworked, and the test fails until it is.
     */
    private static final Map<String, Set<String>> KNOWN_FOLLOWING = Map.ofEntries(
            // What joins the elements of a list, or ends them: after the last element, the comma, "and", "or", the
            // period or the new line that does not begin one more element is read again by what follows the list.
            following("Activations.BEGUN_BY_ACT", ",", ".", "and", "or"),
            following("Activations.COST", ",", "or"),
            following("Activations.SYMBOL_COSTS", ",", "or"),
            following("Activations.TRIGGERED", ","),
            following("Changes.ABILITIES", ",", "and"),
            following("Changes.CHANGES", "and"),
            following("Clauses.AFTER_ACTS", ",", ".", "and"),
            following("Clauses.AFTER_ACTS_AND_COMMA", ",", ".", "and"),
            following("Clauses.ALL_TO_EXILE", "and"),
            following("Clauses.CONTROL_THIS_TURN", "and"),
            following("Clauses.COUNTERS_OF_KIND", ","),
            following("Clauses.COUNTERS_OR_REMOVAL", "or"),
            following("Clauses.DEALT", "and"),
            following("Clauses.ENDING", ",", ".", "and"),
            following("Clauses.EXILE", "and"),
            following("Clauses.IF", ","),
            following("Clauses.IF_ITS_A", ","),
            following("Clauses.IF_YOU", ","),
            following("Clauses.MAY", ",", "and"),
            following("Clauses.MORE_ABILITIES_THIS_TURN", ","),
            following("Clauses.MORE_THAN_PROTECTION_THIS_TURN", ","),
            following("Clauses.MORE_THAN_SIZE", "and"),
            following("Clauses.OF_PLAYERS", ",", "and"),
            following("Clauses.OF_THE_PLAYER", ",", "and"),
            following("Clauses.REST_OF_SENTENCE", ",", ".", "and"),
            following("Clauses.SAID_BY_ACT", ",", ".", "and"),
            following("Clauses.SAID_OF_YOU", ",", ".", "and"),
            following("Clauses.SENTENCE_BUT_CHOOSE", ",", ".", "and"),
            following("Clauses.TOKENS", ","),
            following("Clauses.YOU_ACT", ",", "and"),
            following("Conditions.CONTROLLED", "and"),
            following("Costs.COST", ","),
            following("Paragraphs.KEYWORDS", ","),
            following("Paragraphs.OF_SPELL", ","),
            following("Paragraphs.PERMANENT", "\n"),
            following("Paragraphs.SPELL", "\n"),
            following("Statics.AND_MORE", "and"),
            following("Statics.CANT_BLOCK", ","),
            following("Statics.CONDITIONAL", ","),
            following("Statics.DEFINED_SIZE", "and"),
            following("Statics.GETS", "and"),
            following("Statics.HAVE", "and"),
            following("Statics.IF", ","),
            following("Statics.PREDICATE", "and"),
            following("TokenTexts.KEYWORDS", ",", "and"),
            // Words: an optional adjective, preposition or condition before something that can begin with the same one.
            following("Amounts.FOR_EACH_OF_ITS", "that"),
            following("CardClauses.UNTIL_CARD", "with"),
            following("Clauses.AFTER_THIS", ",", "and", "at", "if", "unless"),
            following("Clauses.AND_ALL_DO", "at", "if", "unless"),
            following("Clauses.AND_OBJECTS_DO", "at", "if", "unless"),
            following("Clauses.CHOOSES_TARGET", "another"),
            following("Clauses.CLAUSE_BUT_ACT_OR_CHOOSE", "at", "if", "unless"),
            following("Clauses.HAVE", "of"),
            following("Clauses.PUT", "on"),
            following("Clauses.SACRIFICE", "of"),
            following("Clauses.SAID_OF_OBJECTS", ",", "and", "at", "if", "unless"),
            following("Clauses.SAID_OF_THIS", ",", "and", "at", "if", "unless"),
            following("Clauses.SAID_OTHERWISE", ",", ".", "and", "at", "if", "unless"),
            following("Clauses.STEP_ABOUT", ",", ".", "and", "at", "if", "unless"),
            following("Clauses.THEIR_ACTION", "of"),
            following("Clauses.THE_PLAYERS_ACTION", "of"),
            following("Clauses.YOUR_ACTION", "of"),
            following("Nouns.DESCRIBED_AFTER_ADJECTIVE", "attacking", "other"),
            following("Nouns.NOUN", "attacking", "other"),
            following("Nouns.NOUN_BUT_OTHER", "attacking", "other"),
            following("Nouns.PERMANENT", "attacking", "other"),
            following("Nouns.PERMANENT_OR_CARD", "attacking", "other"),
            following("Nouns.PERMANENT_OR_SPELL", "attacking", "other"),
            following("References.TARGETED", "of", "that"));

    @Test
    void alternativesBeginWithDifferentWords() throws Exception {
        var found = shared();
        var unexpected = new ArrayList<String>();
        found.forEach((owner, words) -> {
            var known = KNOWN.getOrDefault(owner, Set.of());
            for (var word : words) {
                if (!known.contains(word.toLowerCase(Locale.ROOT))) {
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

    /** Nothing optional is followed by something that begins with the same word, which would then be read twice. */
    @Test
    void optionalPartsBeginUnlikeWhatFollowsThem() throws Exception {
        var found = following(GRAMMAR);
        var unexpected = new ArrayList<String>();
        found.forEach((owner, words) -> {
            var known = KNOWN_FOLLOWING.getOrDefault(owner, Set.of());
            for (var word : words) {
                if (!known.contains(word)) {
                    unexpected.add(owner + ": " + word);
                }
            }
        });

        assertThat(unexpected).isEmpty();
    }

    @Test
    void knownPlacesStillShareTheirWords() throws Exception {
        var found = following(GRAMMAR);
        var stale = new ArrayList<String>();
        KNOWN_FOLLOWING.forEach((owner, words) -> {
            for (var word : words) {
                if (!found.getOrDefault(owner, Set.of()).contains(word)) {
                    stale.add(owner + ": " + word);
                }
            }
        });

        assertThat(stale).isEmpty();
    }

    /** "If" begins the sentences that change the one before them and the next instruction: it is one choice. */
    @Test
    void noSentenceIsFollowedByTwoReadingsOfIf() throws Exception {
        assertThat(following(GRAMMAR).values()).noneMatch(words -> words.contains("If"));
    }

    /** A test of the test: an optional sentence before an instruction that begins with the same word is found. */
    @Test
    void findsAnOptionalPartBeforeTheSameWord() throws Exception {
        assertThat(following(List.of(Following.class)))
                .containsOnly(
                        Map.entry("Following.TWICE", Set.of("If")),
                        Map.entry("Following.REPEATED", Set.of("If")),
                        Map.entry("Following.RECURSIVE", Set.of("If")));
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

    private static Map.Entry<String, Set<String>> following(String owner, String... words) {
        return Map.entry(owner, Set.of(words));
    }

    /** Returns, for each constant with such a place, the first words that an optional part and what follows share. */
    private static Map<String, Set<String>> following(List<Class<?>> grammar) throws ReflectiveOperationException {
        var shared = new TreeMap<String, Set<String>>();
        for (var following : GrammarWalk.followings(grammar)) {
            shared.computeIfAbsent(following.owner(), _ -> new TreeSet<>()).addAll(following.words());
        }
        return shared;
    }

    private static Map.Entry<String, Set<String>> known(String owner, String words) {
        return Map.entry(owner, Set.of(words.split(" ")));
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

    /** The defect in a sequence: "If" is read by the optional sentence, and again by the instruction after it. */
    static final class Following {
        static final Parser<String> SENTENCE = Words.phrase("Draw a card.");

        static final Parser<String> TWICE = Parser.sequence(
                SENTENCE.optionallyFollowedBy(Words.phrase("If you do, lose 1 life."), (first, next) -> first + next),
                Words.phrase("If you can't, gain 1 life."),
                (first, next) -> first + next);

        static final Parser<List<String>> REPEATED = SENTENCE.optionallyFollowedBy(
                        Words.phrase("If you do, lose 1 life."), (first, next) -> first + next)
                .then(Parser.anyOf(Words.phrase("If you can't, gain 1 life."), Words.phrase("Discard a card."))
                        .atLeastOnce());

        /** The optional sentence ends a rule that is defined by itself. */
        static final Parser<String> RECURSIVE = Parser.sequence(
                Parser.<String>define(more -> Parser.anyOf(
                        Words.phrase("Then").then(more),
                        SENTENCE.optionallyFollowedBy(
                                Words.phrase("If you do, lose 1 life."), (first, next) -> first + next))),
                Words.phrase("If you can't, gain 1 life."),
                (first, next) -> first + next);

        /** One choice after "If": nothing is found. */
        static final Parser<String> ONCE = SENTENCE.optionallyFollowedBy(
                Words.phrase("If").then(Parser.anyOf(Words.phrase("you do,"), Words.phrase("you can't,"))),
                (first, next) -> first + next);
    }

    /** The same words, read once. */
    static final class Sound {
        static final Parser<String> COMBAT = Words.phrase("can't be blocked")
                .optionallyFollowedBy(
                        Parser.anyOf(Words.phrase("except by"), Words.phrase("by")),
                        (blocked, by) -> blocked + " " + by);
    }
}
