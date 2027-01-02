package be.imgn.mtg.parser;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What an ability has mentioned so far, which words such as "it" and "that player" refer to. */
final class Scope {
    private final List<Mention> subjects;
    private final boolean isLater;
    private final Set<Selection.OfObjects> objects = new LinkedHashSet<>();
    private final Set<Selection.OfPlayers> players = new LinkedHashSet<>();
    private final Set<Selection.OfObjects> spells = new LinkedHashSet<>();
    private final Set<Selection.OfObjects> causes = new LinkedHashSet<>();
    private Optional<PlayerZone.Library> revealedFrom = Optional.empty();
    private Optional<ObjectFilter> lastRevealed = Optional.empty();
    private Optional<CounterKind> counters = Optional.empty();
    private Optional<Amount> counted = Optional.empty();
    private Optional<Selection.OfObjects> group = Optional.empty();
    private Optional<Objects> oneOf = Optional.empty();
    private Optional<Selection.Reference> among = Optional.empty();
    private boolean hasCreated;
    private boolean hasSacrificed;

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
        mode.counters = counters;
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
        later.causes.addAll(causes);
        players.forEach(later::mention);
        later.counters = counters;
        later.counted = counted;
        later.group = group;
        later.hasCreated = hasCreated;
        later.hasSacrificed = hasSacrificed;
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
        lastRevealed = Optional.of(card);
    }

    /**
     * Returns the card that ended the revealing, when the text names it by its kind, as in "the revealed land card":
     * the kind must be the one that was looked for.
     */
    @Rule({"608.2c", "701.20a"})
    Selection.OfObjects lastRevealed(ObjectFilter kind) {
        if (!lastRevealed.equals(Optional.of(kind))) {
            throw new UnclearTextException("It is not clear which revealed card is meant");
        }
        return new Selection.LastRevealed();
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

    /**
     * Returns "the rest" and "all other cards revealed this way": the cards that were revealed from a library, other
     * than the one that ended the revealing.
     */
    @Rule("701.20b")
    Selection.OfObjects otherRevealed() {
        if (lastRevealed.isEmpty()) {
            throw new UnclearTextException("No card ended a revealing");
        }
        return new Selection.Every(new Objects(
                revealedFrom(),
                Nouns.allOf(List.of(new Selection.Revealed(), new ObjectFilter.Other(new Selection.LastRevealed())))));
    }

    /** Returns the cards that "that many" counts, if cards were mentioned. */
    private Optional<Selection.OfObjects> mentionedCards() {
        return objects.stream().filter(Scope::isCards).findFirst();
    }

    /** Mentions a spell that is being cast, which is not a permanent while the ability is about it. */
    @Rule("112.1")
    void mentionSpell(Selection.OfObjects spell) {
        spells.add(spell);
        mention(spell);
    }

    /** Mentions the spell or ability that an event is caused by, which is neither "it" nor "that creature". */
    @Rule("115.1")
    void mentionCause(Selection.OfObjects spellOrAbility) {
        causes.add(spellOrAbility);
    }

    /** Returns what "that spell or ability" is: the only one that was mentioned. */
    @Rule("115.1")
    Selection.OfObjects spellOrAbility() {
        return then(only(causes, "that spell or ability"));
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
            return new Selection.LastRevealed();
        }
        return objects.stream()
                .filter(Scope::isCards)
                .findFirst()
                .orElseThrow(() -> new UnclearTextException("No cards were mentioned"));
    }

    /** Returns what "the copy" is: the copy that the words before made. */
    @Rule("707.12")
    Selection.OfObjects copy() {
        if (!objects.contains(new Selection.TheCopy())) {
            throw new UnclearTextException("Nothing was copied");
        }
        return new Selection.TheCopy();
    }

    /** Returns the cards that were "revealed this way". */
    @Rule("701.20a")
    Selection.OfObjects revealed() {
        if (!objects.contains(new Selection.Revealed())) {
            throw new UnclearTextException("Nothing was revealed");
        }
        return new Selection.Revealed();
    }

    /** Mentions counters of a kind, which "them" in "remove all of them" then refers to. */
    @Rule("122.1")
    void mentionCounters(CounterKind kind) {
        counters = Optional.of(kind);
    }

    /** Returns the kind of the counters that were mentioned. */
    @Rule("122.1")
    CounterKind counters() {
        return counters.orElseThrow(() -> new UnclearTextException("No counters were mentioned"));
    }

    /** Mentions a number that the instructions make, which "that many" then refers to. */
    @Rule("608.2c")
    void count(Amount amount) {
        counted = Optional.of(amount);
    }

    /**
     * Returns what "that many" is: the last number that the instructions made, or the number of cards that they found,
     * or else the number of the event.
     */
    @Rule({"608.2c", "608.2h"})
    Amount thatMany() {
        return counted.or(() -> mentionedCards().map(Amount.Count::new)).orElseGet(Amount.EventAmount::new);
    }

    /** Mentions that the instructions create tokens, which "them" then refers to. */
    @Rule("111.1")
    void mentionCreated() {
        hasCreated = true;
    }

    /**
     * Mentions that a spell has the same name as one of the cards that an object exiled, as a condition does. That one
     * card is then what "the other" is not.
     */
    @Rule({"201.2a", "607.2a"})
    void mentionOneOf(Selection.Reference cards, Selection.OfObjects named) {
        if (!(named instanceof Selection.FromEvent)) {
            throw new UnclearTextException("It is not clear what has the same name as one of the cards");
        }
        among = Optional.of(cards);
        oneOf = Optional.of(new Objects(
                Zone.EXILE, Nouns.allOf(List.of(cards, new ObjectFilter.SharesWith(Characteristic.NAME, named)))));
    }

    /**
     * Returns what "the other" is, after "one of the cards": each of those cards but one. That one is a subject,
     * because it stays the same card, and when several cards could be it, the controller chooses.
     */
    @Rule({"607.3", "608.2c"})
    Selection.OfObjects theOther() {
        if (oneOf.isEmpty() || among.isEmpty()) {
            throw new UnclearTextException("Nothing was mentioned that \"the other\" could be the other of");
        }
        var one = subject(new Selection.Chosen(new Selection.You(), Amount.of(1), oneOf.get()));
        return new Selection.Every(
                new Objects(Zone.EXILE, Nouns.allOf(List.of(among.get(), new ObjectFilter.Other(one)))));
    }

    /** Mentions all the objects of a description, as a condition does, which "them" then refers to. */
    @Rule("608.2c")
    void mentionGroup(Selection.OfObjects all) {
        group = Optional.of(all);
    }

    /**
     * Returns what "them" is: the tokens that the instructions created, the cards that they found, revealed, looked at
     * or let a player choose, or all the objects that a condition is about. With more than one of these, it is not
     * clear.
     */
    @Rule({"111.1", "608.2c"})
    Selection.OfObjects them() {
        var cards = mentionedCards();
        var meanings = Stream.of(hasCreated, cards.isPresent(), group.isPresent())
                .filter(Boolean::booleanValue)
                .count();
        if (meanings != 1) {
            throw new UnclearTextException("It is not clear what \"them\" refers to");
        }
        if (group.isPresent()) {
            return group.get();
        }
        return hasCreated ? then(new Selection.Created()) : cards();
    }

    /** Mentions that the instructions have a player sacrifice a permanent, which "that creature" then refers to. */
    @Rule("701.21a")
    void mentionSacrificed() {
        hasSacrificed = true;
    }

    /** Returns what "that creature" is in "that creature's power": what was sacrificed, or else the other object. */
    @Rule("608.2h")
    Selection.OfObjects thatOne() {
        return hasSacrificed ? new Selection.Sacrificed() : that();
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
        return isLater && (object instanceof Selection.FromEvent || object instanceof Selection.Created)
                ? subject(object)
                : object;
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
