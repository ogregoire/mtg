package be.imgn.mtg.engine.play;

import static be.imgn.gaia.core.collect.Maps.mapCopy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Choices;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.CoinSide;
import be.imgn.mtg.oracle.value.Condition;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** The instructions of a spell or ability while they are followed. */
public final class Resolution {
    private final Resolver resolver;
    private Frame frame;
    private final Map<ObjectId, ObjectId> moved = new LinkedHashMap<>();
    private final List<Selection.OfObjects> unregenerable = new ArrayList<>();
    private Optional<List<Effect>> all = Optional.empty();
    private boolean hasNoEffect;

    Resolution(Resolver resolver, Frame frame, Map<ObjectId, ObjectId> moved) {
        this.resolver = resolver;
        this.frame = frame;
        this.moved.putAll(moved);
        this.moved.putAll(Happened.moves(frame.event().stream().toList()));
    }

    Resolver resolver() {
        return resolver;
    }

    Frame frame() {
        return frame;
    }

    GameState state() {
        return resolver.state();
    }

    /** Returns what the words of the effect refer to now. */
    @Rule("608.2h")
    Context context() {
        return context((_, _) -> true);
    }

    private Context context(BiPredicate<PlayerId, ObjectView> possible) {
        return new Context(resolver.queries(), resolver.table().current(), frame, new Choices() {
            @Override
            public List<ObjectView> choose(PlayerId chooser, int minimum, int maximum, List<ObjectView> among) {
                return resolver.asker().choose(chooser, Question.OBJECTS, minimum, maximum, among);
            }

            @Override
            public PlayerId choosePlayer(PlayerId chooser, List<PlayerId> among) {
                return resolver.asker().chooseOne(chooser, Question.PLAYER, among);
            }

            @Override
            public boolean isPossible(PlayerId chooser, ObjectView object) {
                return possible.test(chooser, object);
            }

            @Override
            public List<Subject> fix(int index, Supplier<List<Subject>> now) {
                return fixed(index, now);
            }
        });
    }

    /** What a subject refers to the first time is what it refers to from then on. */
    @Rule("608.2c")
    private List<Subject> fixed(int index, Supplier<List<Subject>> now) {
        var known = memory().get(Memory.FIXED);
        if (known.containsKey(index)) {
            return known.get(index);
        }
        var first = List.copyOf(now.get());
        var all = new LinkedHashMap<>(memory().get(Memory.FIXED));
        all.put(index, first);
        remember(memory().with(Memory.FIXED, Map.copyOf(all)));
        return first;
    }

    /** Fixes every subject, for words that are followed later and still mean what these words mean now. */
    @Rule("603.7c")
    void fixSubjects() {
        var mentions = memory().get(Memory.MENTIONS);
        for (var index = 0; index < mentions.size(); index++) {
            if (mentions.get(index) instanceof Selection) {
                resolver.queries().subjects(new Selection.Subject(index), context());
            }
        }
    }

    int count(Amount amount) {
        return Math.max(0, resolver.queries().count(amount, context()));
    }

    /** Returns players in the order in which they make choices. */
    @Rule({"101.4", "608.2e"})
    List<PlayerId> players(Selection.OfPlayers players) {
        var chosen = resolver.queries().players(players, context());
        return state().playersFromActive().stream().filter(chosen::contains).toList();
    }

    /** Returns the selected objects that still exist, or that this spell or ability can find in their new zone. */
    @Rule({"400.7e", "400.7j", "608.2b"})
    List<ObjectView> objects(Selection.OfObjects objects) {
        return objects(objects, (_, _) -> true);
    }

    /** Returns the selected objects, of which players choose only those that the effect can do something with. */
    @Rule("608.2d")
    List<ObjectView> objects(Selection.OfObjects objects, BiPredicate<PlayerId, ObjectView> possible) {
        return resolver.queries().subjects(objects, context(possible)).stream()
                .flatMap(subject -> subject instanceof ObjectId id ? find(id).stream() : Stream.empty())
                .distinct()
                .toList();
    }

    private Optional<ObjectView> find(ObjectId id) {
        var found = id;
        while (moved.containsKey(found)) {
            found = moved.get(found);
        }
        return resolver.table().current().current(found);
    }

    /** Returns the words of this effect for something that happens later, about the objects as they are now. */
    @Rule({"400.7j", "603.7c"})
    Frame lasting() {
        return new Frame(
                find(frame.source()).map(ObjectView::id).orElse(frame.source()),
                frame.you(),
                frame.targets().stream()
                        .map(targets -> targets.stream()
                                .map(target -> target instanceof ObjectId id
                                        ? find(id).map(ObjectView::id).orElse(id)
                                        : target)
                                .toList())
                        .toList(),
                frame.event(),
                frame.x(),
                frame.memory().with(Memory.FIXED, still(frame.memory().get(Memory.FIXED))));
    }

    private Map<Integer, List<Subject>> still(Map<Integer, List<Subject>> fixed) {
        var found = new LinkedHashMap<Integer, List<Subject>>();
        fixed.forEach((index, subjects) -> found.put(
                index,
                subjects.stream()
                        .map(subject -> subject instanceof ObjectId id
                                ? find(id).map(ObjectView::id)
                                        .map(Subject.class::cast)
                                        .orElse(id)
                                : subject)
                        .toList()));
        return Map.copyOf(found);
    }

    /**
     * Puts objects into zones, and remembers which ones really arrived there. A card in a hidden zone can't be found
     * any more, so what is remembered is the object that it was before.
     *
     * @return the objects that arrived, by what they were before
     */
    @Rule({"400.7j", "607.2a", "608.2c"})
    Map<ObjectId, ObjectId> move(List<Action.Move> moves) {
        var happened = perform(moves);
        var arrivals = new LinkedHashMap<ObjectId, ObjectId>();
        var zones = new EnumMap<Zone, List<ObjectId>>(Zone.class);
        zones.putAll(memory().get(Memory.MOVED));
        for (var move : moves) {
            if (happened.zones().get(move.object()) == move.to()) {
                var arrived = happened.moved().getOrDefault(move.object(), move.object());
                arrivals.put(move.object(), arrived);
                if (move.to() == Zone.EXILE) {
                    state().exiledWith(frame.source(), arrived);
                }
                zones.merge(
                        move.to(),
                        List.of(arrived),
                        (before, added) ->
                                Stream.concat(before.stream(), added.stream()).toList());
            }
        }
        remember(memory().with(Memory.MOVED, mapCopy(zones)));
        return arrivals;
    }

    /**
     * Exiles cards, and remembers which cards these instructions just exiled and which player exiled each of them.
     *
     * @param by who exiles each of the objects
     */
    @Rule("608.2c")
    void exile(List<Action.Move> moves, Function<ObjectId, PlayerId> by) {
        var exilers = new LinkedHashMap<>(memory().get(Memory.EXILERS));
        var arrivals = move(moves);
        arrivals.forEach((before, card) -> exilers.put(card, by.apply(before)));
        remember(memory().with(Memory.JUST_EXILED, List.copyOf(arrivals.values()))
                .with(Memory.EXILERS, Map.copyOf(exilers)));
    }

    Happened perform(List<? extends Action> actions) {
        var happened = resolver.performer().perform(actions);
        moved.putAll(happened.moved());
        return happened;
    }

    /**
     * Follows instructions. What they say can't be regenerated can't be, from before the first of them until all of
     * them are followed, because such an effect must exist before the destruction. Where one of them says what X is, X
     * is that amount, counted now, for all of them: the definition is read before the instructions that it follows on
     * the card.
     */
    @Rule({"107.3c", "608.2c", "614.17a", "701.19c"})
    void follow(List<Effect> effects) {
        if (all.isEmpty()) {
            all = Optional.of(effects);
        }
        var definition = effects.stream()
                .filter(Effect.XIs.class::isInstance)
                .map(Effect.XIs.class::cast)
                .findFirst();
        if (definition.isPresent()) {
            withX(count(definition.get().amount()), () -> followInOrder(effects));
        } else {
            followInOrder(effects);
        }
    }

    private void followInOrder(List<Effect> sentences) {
        var effects = tiesFirst(sentences);
        var protectedBefore = unregenerable.size();
        effects.stream()
                .flatMap(effect ->
                        effect instanceof Effect.CantBeRegenerated(var objects) ? Stream.of(objects) : Stream.empty())
                .forEach(unregenerable::add);
        var earlier = state().rules();
        effects.stream().filter(Resolution::isAboutCountering).forEach(this::carryOut);
        effects.stream().filter(effect -> !isAboutCountering(effect)).forEach(this::carryOut);
        state().endRules(rule -> rule.effect() instanceof Continuous.Replace replace
                && replace.event() instanceof EventPattern.Countered
                && !earlier.contains(rule));
        unregenerable.subList(protectedBefore, unregenerable.size()).clear();
    }

    /**
     * Returns the instructions in the order in which they are followed. A sentence that says what happens "if two or
     * more … are tied" comes after the instruction that needs one winner on the card, and is followed before it: nobody
     * is "the player who exiled the card with the greatest mana value" while players are tied.
     */
    @Rule("608.2c")
    private static List<Effect> tiesFirst(List<Effect> effects) {
        var ordered = new ArrayList<>(effects);
        for (var index = 1; index < ordered.size(); index++) {
            if (ordered.get(index) instanceof Effect.If branch && branch.condition() instanceof Condition.Tied) {
                Collections.swap(ordered, index - 1, index);
            }
        }
        return ordered;
    }

    private void carryOut(Effect effect) {
        if (!hasNoEffect) {
            resolver.perform(effect, this);
        }
    }

    /** From now on, the spell or ability has no effect: none of the instructions that are left are followed. */
    @Rule({"101.3", "608.2c"})
    void stop() {
        hasNoEffect = true;
    }

    /**
     * Returns whether the player who flips a coin for these instructions calls a side. That is so unless the
     * instructions care only about whether the coin comes up heads or tails.
     */
    @Rule("705.2")
    boolean callsFlips() {
        return memory().get(Memory.REPLACED_FLIP).orElseGet(() -> !mentionsSide(all.orElse(List.of())));
    }

    private static boolean mentionsSide(Object element) {
        return switch (element) {
            case CoinSide _ -> true;
            case Collection<?> parts -> parts.stream().anyMatch(Resolution::mentionsSide);
            case Optional<?> part -> part.filter(Resolution::mentionsSide).isPresent();
            case Record parts ->
                Arrays.stream(parts.getClass().getRecordComponents()).anyMatch(component -> {
                    try {
                        return mentionsSide(component.getAccessor().invoke(parts));
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException("the model consists of public records", e);
                    }
                });
            default -> false;
        };
    }

    /**
     * Returns whether an instruction says what happens instead when a spell is countered. It comes after the
     * instruction that counters the spell, and must apply before it: "Counter target spell. If that spell is countered
     * this way, exile it instead". It is only about that way of countering, so it ends with these instructions.
     */
    @Rule({"608.2c", "614.1a"})
    private static boolean isAboutCountering(Effect effect) {
        return effect instanceof Effect.Apply apply
                && apply.effect() instanceof Continuous.Replace replace
                && replace.event() instanceof EventPattern.Countered;
    }

    /** Returns whether regeneration can replace the destruction of a permanent by these instructions. */
    @Rule("701.19c")
    boolean canBeRegenerated(ObjectView permanent) {
        return unregenerable.stream().noneMatch(objects -> objects(objects).contains(permanent));
    }

    /** Follows instructions in which X is a number that the text gives, or that a player chooses now. */
    @Rule({"107.3c", "107.3f"})
    private void withX(int x, Runnable instructions) {
        var before = frame.x();
        frame = frame.withX(x);
        instructions.run();
        frame = frame.withX(before);
    }

    /** Gives X the value that a player chose as the instructions are followed, from now on. */
    @Rule("107.3f")
    void chooseX(int x) {
        frame = frame.withX(x).with(memory().with(Memory.X_CHOSEN, true));
    }

    void found(Map<ObjectId, ObjectId> objects) {
        moved.putAll(objects);
    }

    Memory memory() {
        return frame.memory();
    }

    /** Changes what later words of this spell or ability refer to. */
    @Rule("608.2c")
    void remember(Memory memory) {
        frame = frame.with(memory);
    }
}
