package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** What an ability has mentioned so far, which words such as "it" and "that player" refer to. */
final class Scope {
    private final List<Mention> subjects;
    private final boolean isLater;
    private final Set<Selection.OfObjects> objects = new LinkedHashSet<>();
    private final Set<Selection.OfPlayers> players = new LinkedHashSet<>();
    private final Set<Selection.OfObjects> spells = new LinkedHashSet<>();
    private Optional<PlayerZone.Library> revealedFrom = Optional.empty();
    private Optional<Selection.OfObjects> lastRevealed = Optional.empty();

    Scope() {
        this(new ArrayList<>());
    }

    private Scope(List<Mention> subjects) {
        this(subjects, false);
    }

    private Scope(List<Mention> subjects, boolean isLater) {
        this.subjects = subjects;
        this.isLater = isLater;
    }

    /** Returns the scope of a mode, which knows what was mentioned before the modes, and has targets of its own. */
    @Rule("700.2")
    Scope mode() {
        var mode = new Scope();
        mode.objects.addAll(objects);
        mode.players.addAll(players);
        mode.spells.addAll(spells);
        return mode;
    }

    /**
     * Returns the scope of a delayed triggered ability. It shares the subjects. What its words refer back to is what
     * the words before it were about, not what its own event is about, so that becomes a subject when it is referred
     * to.
     */
    @Rule("603.7c")
    Scope later() {
        var later = new Scope(subjects, true);
        objects.forEach(later::mention);
        later.spells.addAll(spells);
        players.forEach(later::mention);
        return later;
    }

    /** Adds one use of the word "target", and returns the subject that it is. */
    @Rule("115.3")
    Selection.Subject target(Target spec) {
        subjects.add(spec);
        return new Selection.Subject(subjects.size() - 1);
    }

    /** Makes a subject of what later words refer back to, and returns it. The same thing is only one subject. */
    @Rule("608.2c")
    Selection.Subject subject(Selection mentioned) {
        if (!subjects.contains(mentioned)) {
            subjects.add(mentioned);
        }
        return new Selection.Subject(subjects.indexOf(mentioned));
    }

    List<Mention> subjects() {
        return List.copyOf(subjects);
    }

    /** Mentions an object or cards. "Those cards" are always the last ones. */
    void mention(Selection.OfObjects object) {
        if (isCards(object)) {
            objects.removeIf(Scope::isCards);
            revealedFrom = Optional.empty();
            lastRevealed = Optional.empty();
        }
        objects.add(object);
    }

    void mention(Selection.OfPlayers player) {
        players.add(player);
    }

    /**
     * Mentions the cards that are revealed from the top of a library until a card of a kind is. "That card" is then the
     * card of that kind, and the others are "the rest".
     */
    @Rule({"608.2c", "701.20a"})
    void revealUntil(PlayerZone.Library library, ObjectFilter card) {
        mention(new Selection.Revealed());
        revealedFrom = Optional.of(library);
        lastRevealed = Optional.of(new Selection.Every(amongRevealed(card)));
    }

    /** Returns the library that cards were revealed from until a card of a kind was. */
    PlayerZone.Library revealedFrom() {
        return revealedFrom.orElseThrow(() -> new UnclearTextException("No cards were revealed from a library"));
    }

    /** Returns the cards of a kind among those that were revealed from a library and are still in it. */
    @Rule("701.20b")
    Objects amongRevealed(ObjectFilter cards) {
        return new Objects(revealedFrom(), Nouns.allOf(List.of(cards, new Selection.Revealed())));
    }

    /** Returns the cards that were revealed from a library and are still in it, such as "the rest". */
    @Rule("701.20b")
    Selection.OfObjects stillRevealed() {
        return new Selection.In(revealedFrom(), new Selection.Revealed());
    }

    /** Returns the cards that "that many" counts, if cards were mentioned. */
    Optional<Selection.OfObjects> mentionedCards() {
        return objects.stream().filter(Scope::isCards).findFirst();
    }

    /** Mentions a spell that is being cast, which is not a permanent while the ability is about it. */
    @Rule("112.1")
    void mentionSpell(Selection.OfObjects spell) {
        spells.add(spell);
        mention(spell);
    }

    /** Returns what "it" is: the only object mentioned, because a guess would be a wrong model. */
    Selection.OfObjects it() {
        return then(only(objects, "it"));
    }

    /**
     * Returns what "it" is where only a permanent can be meant, as in "untap it": the only object mentioned that is not
     * a spell.
     */
    @Rule({"110.1", "701.26b"})
    Selection.OfObjects permanent() {
        return then(
                only(objects.stream().filter(object -> !spells.contains(object)).collect(Collectors.toSet()), "it"));
    }

    /** Returns what "that creature" is: the only object mentioned besides the one with the ability. */
    Selection.OfObjects that() {
        return then(only(
                objects.stream()
                        .filter(object -> !(object instanceof Selection.This))
                        .collect(Collectors.toSet()),
                "that object"));
    }

    /** Returns what "both creatures" are: the two objects mentioned. */
    Selection.OfObjects both() {
        if (objects.size() != 2) {
            throw new UnclearTextException("\"both\" can refer to %d things: %s".formatted(objects.size(), objects));
        }
        return new Selection.Together(List.copyOf(objects));
    }

    /** Returns the cards that were last found, revealed, looked at or chosen, such as "that card" after a search. */
    Selection.OfObjects cards() {
        if (lastRevealed.isPresent()) {
            return lastRevealed.get();
        }
        return objects.stream()
                .filter(Scope::isCards)
                .findFirst()
                .orElseThrow(() -> new UnclearTextException("No cards were mentioned"));
    }

    /** Returns the cards that were "revealed this way". */
    @Rule("701.20a")
    Selection.OfObjects revealed() {
        if (!objects.contains(new Selection.Revealed())) {
            throw new UnclearTextException("Nothing was revealed");
        }
        return new Selection.Revealed();
    }

    private static boolean isCards(Selection.OfObjects object) {
        return switch (object) {
            case Selection.Found _, Selection.Revealed _, Selection.LookedAt _, Selection.ChosenCards _ -> true;
            default -> false;
        };
    }

    Selection.OfPlayers thatPlayer() {
        return then(only(players, "that player"));
    }

    /** In a delayed ability, something from the event of the words before it is a subject of those words. */
    @Rule("603.7c")
    private Selection.OfObjects then(Selection.OfObjects object) {
        return isLater && object instanceof Selection.FromEvent ? subject(object) : object;
    }

    @Rule("603.7c")
    private Selection.OfPlayers then(Selection.OfPlayers player) {
        if (!isLater) {
            return player;
        }
        return switch (player) {
            case Selection.FromEvent event -> subject(event);
            case Selection.OwnerOf owner -> new Selection.OwnerOf(then(owner.objects()));
            case Selection.ControllerOf controller -> new Selection.ControllerOf(then(controller.objects()));
            default -> player;
        };
    }

    private static <T> T only(Set<T> candidates, String words) {
        if (candidates.size() != 1) {
            throw new UnclearTextException(
                    "\"%s\" can refer to %d things: %s".formatted(words, candidates.size(), candidates));
        }
        return candidates.iterator().next();
    }
}
