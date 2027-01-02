package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.ChosenMode;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Lets a player choose the modes and targets of a spell or ability on the stack. */
@GameScoped
final class Announcer {
    /** The zones that each player has one of. */
    @Rule("400.1")
    private static final Set<Zone> OWN = Set.of(Zone.LIBRARY, Zone.HAND, Zone.GRAVEYARD);

    private final Table table;
    private final Queries queries;
    private final Targeting targeting;
    private final Asker asker;

    @Inject
    Announcer(Table table, Queries queries, Targeting targeting, Asker asker) {
        this.table = table;
        this.queries = queries;
        this.targeting = targeting;
        this.asker = asker;
    }

    /** What can be a target, be enchanted or be equipped. */
    Targeting targeting() {
        return targeting;
    }

    /** Returns what the words of an object on the stack refer to. Inherited targets come before its own. */
    @Rule({"109.5", "113.7", "603.7c"})
    static Frame frame(ObjectView object, List<Mention> subjects, List<List<Subject>> targets) {
        var announcement = object.object().announcement();
        var mentions = Stream.concat(announcement.memory().get(Memory.MENTIONS).stream(), subjects.stream())
                .toList();
        var all = new ArrayList<List<Subject>>();
        var source = object.id();
        if (object.object().nature() instanceof Nature.StackAbility ability) {
            source = ability.source();
            all.addAll(ability.inherited());
        }
        all.addAll(targets);
        return new Frame(
                source,
                object.controller(),
                all,
                announcement.event(),
                announcement.x(),
                announcement.memory().with(Memory.MENTIONS, mentions));
    }

    @Rule("601.2d")
    static Frame frame(ObjectView object, ChosenMode mode) {
        var text = StackText.of(object).modes().get(mode.index());
        var frame = frame(object, text.subjects(), mode.targets());
        return mode.division().isEmpty() ? frame : frame.with(frame.memory().with(Memory.DIVISION, mode.division()));
    }

    /** Returns the chosen modes with their targets, or empty if there is no legal choice. */
    @Rule({"601.2b", "601.2c", "603.3c", "603.3d", "700.2a"})
    Optional<List<ChosenMode>> choose(ObjectId id) {
        var object = table.current().known(id);
        var text = StackText.of(object);
        var available = IntStream.range(0, text.modes().size())
                .filter(index -> isPossible(object, text.modes().get(index)))
                .boxed()
                .toList();
        var all = available.size() == text.modes().size();
        var chosen = text.choice()
                .map(quantity -> chooseModes(
                        object, quantity, available, all && entwine(object).isPresent()))
                .orElse(all ? Optional.of(available) : Optional.empty());
        return chosen.map(modes -> modes.stream()
                .map(index -> {
                    var mode = text.modes().get(index);
                    var targets = chooseTargets(object, mode);
                    return new ChosenMode(index, targets, divide(object, mode, targets));
                })
                .toList());
    }

    /**
     * Lets the controller choose modes. With entwine, the player may choose all modes instead of the number specified.
     * The modes are kept in printed order, which is the order in which they are followed.
     */
    @Rule({"601.2b", "700.2a", "702.42a", "702.42b"})
    private Optional<List<Integer>> chooseModes(
            ObjectView object, Quantity quantity, List<Integer> available, boolean canEntwine) {
        var context = queries.context(table.current(), frame(object, List.of(), List.of()));
        var minimum = Quantities.minimum(quantity, context);
        var specified = Math.min(available.size(), Quantities.maximum(quantity, context));
        if (available.isEmpty() || available.size() < minimum) {
            return Optional.empty();
        }
        var maximum = canEntwine ? available.size() : specified;
        var chosen = asker.choose(object.controller(), Question.MODES, minimum, maximum, available);
        if (chosen.size() > specified && chosen.size() < available.size()) {
            throw new IllegalActionException(
                    "%s must choose all modes to entwine, not %d".formatted(object.controller(), chosen.size()));
        }
        return Optional.of(chosen.stream().sorted().toList());
    }

    /** Returns the entwine ability of a spell, if it has one. Several of them are not implemented. */
    @Rule("702.42a")
    Optional<KeywordAbility.Entwine> entwine(ObjectView object) {
        var nature = object.object().nature();
        if (!(nature instanceof Nature.Card || nature instanceof Nature.CardCopy)) {
            return Optional.empty();
        }
        var entwines =
                object.characteristics().keywords(KeywordAbility.Entwine.class).toList();
        if (entwines.size() > 1) {
            throw new UnsupportedElementException(entwines);
        }
        return entwines.stream().findFirst();
    }

    /** Returns whether more modes were chosen for a spell than the number specified, which entwine allows. */
    @Rule("702.42a")
    boolean isEntwined(ObjectView object, List<ChosenMode> modes) {
        var context = queries.context(table.current(), frame(object, List.of(), List.of()));
        return entwine(object).isPresent()
                && StackText.of(object)
                        .choice()
                        .filter(quantity -> modes.size() > Quantities.maximum(quantity, context))
                        .isPresent();
    }

    private boolean isPossible(ObjectView object, Instructions.Plain mode) {
        var frame = frame(object, mode.subjects(), List.of());
        var context = queries.context(table.current(), frame);
        return mode.targets().stream()
                .allMatch(spec ->
                        available(spec.kind(), targeting.candidates(spec.kind(), frame, object.id(), table.current()))
                                >= Quantities.minimum(spec.quantity(), context));
    }

    /** Returns how many of the candidates can be targets together: for a single zone, those of the fullest zone. */
    @Rule({"115.1", "601.2c"})
    private int available(TargetKind kind, List<Subject> candidates) {
        if (!isInSingleZone(kind)) {
            return candidates.size();
        }
        return candidates.stream()
                .mapToInt(candidate -> together(candidate, candidates).size())
                .max()
                .orElse(0);
    }

    private static boolean isInSingleZone(TargetKind kind) {
        return kind instanceof TargetKind.InSingleZone
                || (kind instanceof TargetKind.ChosenBy chosen && isInSingleZone(chosen.kind()));
    }

    /** Returns the candidates that are in the same zone of the same player as one of them. */
    @Rule("400.1")
    private List<Subject> together(Subject one, List<Subject> candidates) {
        return candidates.stream()
                .filter(other -> place(other).equals(place(one)))
                .toList();
    }

    /** Returns the zone that an object is in and, unless all players share that zone, its owner. */
    @Rule({"400.1", "400.3"})
    private List<Object> place(Subject subject) {
        if (!(subject instanceof ObjectId id)) {
            throw new UnsupportedElementException(subject);
        }
        var object = table.current().known(id).object();
        return OWN.contains(object.zone()) ? List.of(object.zone(), object.owner()) : List.of(object.zone());
    }

    /**
     * Lets a player choose targets that must be in a single zone: the first one among those that have enough others
     * with them, and then the others among those that are with it.
     */
    @Rule({"115.1", "601.2c"})
    private List<Subject> chooseTogether(PlayerId chooser, int minimum, int maximum, List<Subject> candidates) {
        if (maximum == 0) {
            return List.of();
        }
        var enough = candidates.stream()
                .filter(candidate -> together(candidate, candidates).size() >= minimum)
                .toList();
        var first = asker.choose(chooser, Question.TARGETS, Math.min(minimum, 1), 1, enough);
        if (first.isEmpty() || maximum == 1) {
            return first;
        }
        var others = together(first.getFirst(), candidates).stream()
                .filter(other -> !other.equals(first.getFirst()))
                .toList();
        var more = asker.choose(
                chooser, Question.TARGETS, Math.max(0, minimum - 1), Math.min(maximum - 1, others.size()), others);
        return Stream.concat(first.stream(), more.stream()).toList();
    }

    @Rule({"115.3", "601.2c"})
    private List<List<Subject>> chooseTargets(ObjectView object, Instructions.Plain mode) {
        var targets = new ArrayList<List<Subject>>();
        for (var spec : mode.targets()) {
            var frame = frame(object, mode.subjects(), targets);
            var context = queries.context(table.current(), frame);
            var candidates = targeting.candidates(spec.kind(), frame, object.id(), table.current());
            var maximum = IntStream.of(
                            candidates.size(),
                            Quantities.maximum(spec.quantity(), context),
                            portions(mode, targets.size(), context))
                    .min()
                    .orElseThrow();
            var chooser = chooser(spec.kind(), object, context);
            var minimum = Quantities.minimum(spec.quantity(), context);
            targets.add(
                    isInSingleZone(spec.kind())
                            ? chooseTogether(chooser, minimum, maximum, candidates)
                            : asker.choose(chooser, Question.TARGETS, minimum, maximum, candidates));
        }
        return targets;
    }

    /** Returns who chooses a target: the controller of the spell or ability, unless its text names another player. */
    @Rule({"101.1", "115.1", "603.3d"})
    private static PlayerId chooser(TargetKind kind, ObjectView object, Context context) {
        if (!(kind instanceof TargetKind.ChosenBy chosen)) {
            return object.controller();
        }
        var choosers = context.queries().players(chosen.chooser(), context);
        if (choosers.size() != 1) {
            throw new UnsupportedElementException(chosen);
        }
        return choosers.getFirst();
    }

    /** Returns how many targets can each get something of what is divided among them. */
    @Rule("601.2d")
    private static int portions(Instructions.Plain mode, int position, Context context) {
        return divided(mode)
                .filter(damage -> ordinal(mode, damage.among()) == position)
                .map(damage -> Math.max(0, context.queries().count(damage.total(), context)))
                .orElse(Integer.MAX_VALUE);
    }

    @Rule("601.2d")
    private Map<Subject, Integer> divide(ObjectView object, Instructions.Plain mode, List<List<Subject>> targets) {
        var context = queries.context(table.current(), frame(object, mode.subjects(), targets));
        return divided(mode)
                .map(damage -> asker.divide(
                        object.controller(),
                        context.queries().count(damage.total(), context),
                        targets.get(ordinal(mode, damage.among()))))
                .orElse(Map.of());
    }

    /** Returns the position of a subject among the targets. */
    @Rule("115.1")
    private static int ordinal(Instructions.Plain mode, Selection.Subject subject) {
        if (!(mode.subjects().get(subject.index()) instanceof Target)) {
            throw new UnsupportedElementException(subject);
        }
        return (int) mode.subjects().subList(0, subject.index()).stream()
                .filter(Target.class::isInstance)
                .count();
    }

    /** Returns the damage or the counters that are divided or distributed among targets. */
    @Rule("601.2d")
    private static Optional<Damage.Divided> divided(Instructions.Plain mode) {
        var divided = Timing.all(mode.effects())
                .flatMap(effect -> switch (effect) {
                    case Effect.DealDamage deal
                    when deal.damage() instanceof Damage.Divided damage -> Stream.of(damage);
                    case Effect.DistributeCounters counters ->
                        Stream.of(new Damage.Divided(counters.total(), counters.among()));
                    default -> Stream.empty();
                })
                .toList();
        if (divided.size() > 1) {
            throw new UnsupportedElementException(divided);
        }
        return divided.stream().findFirst();
    }

    /** Lets a player change the only target of a spell or ability, if there is another legal one. */
    @Rule({"115.7a", "115.7f"})
    Optional<Subject> changeTarget(ObjectView object, PlayerId chooser) {
        var texts = StackText.of(object).modes();
        var modes = new ArrayList<>(object.object().announcement().modes());
        for (var i = 0; i < modes.size(); i++) {
            var mode = modes.get(i);
            for (var j = 0; j < mode.targets().size(); j++) {
                if (!mode.targets().get(j).isEmpty()) {
                    var old = mode.targets().get(j).getFirst();
                    var kind = texts.get(mode.index()).targets().get(j).kind();
                    var frame = frame(
                            object,
                            texts.get(mode.index()).subjects(),
                            mode.targets().subList(0, j));
                    var options = targeting.candidates(kind, frame, object.id(), table.current()).stream()
                            .filter(candidate -> !candidate.equals(old))
                            .toList();
                    if (options.isEmpty()) {
                        return Optional.empty();
                    }
                    var target = asker.chooseOne(chooser, Question.TARGETS, options);
                    modes.set(i, mode.withTarget(j, target));
                    var changed = object.object().announcement().withModes(modes);
                    table.state().update(object.object().withAnnouncement(changed));
                    return Optional.of(target);
                }
            }
        }
        return Optional.empty();
    }

    /** Returns whether a player can put an object onto the battlefield. An Aura needs something to enchant. */
    @Rule({"303.4g", "608.2d"})
    boolean canEnter(ObjectView object, PlayerId player) {
        return !object.characteristics().types().subtypes().contains(EnchantmentType.AURA)
                || !targeting
                        .enchantable(object.controlledBy(player), table.current())
                        .isEmpty();
    }

    /** Returns the chosen modes with only the targets that are still legal. */
    @Rule("608.2b")
    List<ChosenMode> stillLegal(ObjectView object) {
        var modes = StackText.of(object).modes();
        return object.object().announcement().modes().stream()
                .map(chosen -> {
                    var specs = modes.get(chosen.index()).targets();
                    var frame = frame(object, chosen);
                    return new ChosenMode(
                            chosen.index(),
                            IntStream.range(0, specs.size())
                                    .mapToObj(index -> {
                                        var legal = targeting.candidates(
                                                specs.get(index).kind(), frame, object.id(), table.current());
                                        return chosen.targets().get(index).stream()
                                                .filter(legal::contains)
                                                .toList();
                                    })
                                    .toList(),
                            chosen.division());
                })
                .toList();
    }
}
