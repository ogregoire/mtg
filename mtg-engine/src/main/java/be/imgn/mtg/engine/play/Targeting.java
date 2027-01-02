package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CardType;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** Finds what can be a target, and what an Aura can enchant. */
@Singleton
final class Targeting {
    private static final Set<CardType> ANY_TARGET = Set.of(CardType.CREATURE, CardType.PLANESWALKER, CardType.BATTLE);

    private final Queries queries;
    private final RuleEffects rules;

    @Inject
    Targeting(Queries queries, RuleEffects rules) {
        this.queries = queries;
        this.rules = rules;
    }

    /** Returns the legal targets for a spell or ability on the stack. */
    @Rule({"115.1", "115.5", "702.11b", "702.16b", "702.18a"})
    List<Subject> candidates(TargetKind kind, Frame frame, ObjectId onStack, Board board) {
        var source = board.known(frame.source()).controlledBy(frame.you());
        var all = rules.all(board);
        return possible(kind, queries.context(board, frame))
                .filter(subject -> !subject.equals(onStack))
                .filter(subject -> all.stream().noneMatch(rule -> forbids(rule, subject, source, board)))
                .toList();
    }

    private boolean forbids(ActiveRule rule, Subject target, ObjectView source, Board board) {
        var context = queries.context(board, rule.frame());
        return switch (target) {
            case ObjectId object ->
                rule.effect() instanceof Continuous.CantBeTargeted cant
                        && queries.matches(cant.objects(), board.known(object), context)
                        && queries.matches(cant.sources(), source, context);
            case PlayerId player ->
                rule.effect() instanceof Continuous.PlayersHave have
                        && isShroud(have)
                        && queries.players(have.players(), context).contains(player);
        };
    }

    /** Shroud is the only keyword of a player that is implemented. */
    @Rule("702.18a")
    private static boolean isShroud(Continuous.PlayersHave have) {
        if (have.keyword() != KeywordAbility.Simple.SHROUD) {
            throw new UnsupportedElementException(have);
        }
        return true;
    }

    @Rule({"115.2", "115.4"})
    private Stream<Subject> possible(TargetKind kind, Context context) {
        return switch (kind) {
            case TargetKind.AnyTarget _ ->
                Stream.concat(
                        context.board().objects().stream()
                                .filter(object -> object.object().isPermanent()
                                        && object.characteristics().types().cardTypes().stream()
                                                .anyMatch(ANY_TARGET::contains))
                                .map(ObjectView::id),
                        context.board().state().players().stream());
            case Objects objects -> queries.all(objects, context).stream().map(ObjectView::id);
            case TargetKind.Players players ->
                queries.subjects(new Selection.EachPlayer(players.group()), context).stream();
            case TargetKind.ChosenBy chosen -> possible(chosen.kind(), context);
            case TargetKind.InSingleZone single -> possible(single.objects(), context);
            case TargetKind.Either either ->
                either.kinds().stream()
                        .flatMap(option -> possible(option, context))
                        .distinct();
        };
    }

    /**
     * Returns what an Aura can enchant. An Aura without an enchant ability, or that is a creature, enchants nothing.
     */
    @Rule({"303.4a", "303.4c", "303.4d", "702.16c"})
    List<Subject> enchantable(ObjectView aura, Board board) {
        if (aura.characteristics().is(CardType.CREATURE)) {
            return List.of();
        }
        var context = queries.context(board, Frame.of(aura));
        return aura
                .characteristics()
                .keywords(KeywordAbility.Enchant.class)
                .map(enchant -> possible(enchant.target(), context).toList())
                .reduce(Targeting::common)
                .orElse(List.of())
                .stream()
                .filter(subject -> !subject.equals(aura.id()))
                .filter(subject ->
                        !(subject instanceof ObjectId object) || !isProtected(board.known(object), aura, board))
                .toList();
    }

    /**
     * Returns whether an Equipment can equip something: a creature on the battlefield that is not the Equipment itself
     * and that has no protection from it. An Equipment that is also a creature can equip nothing; reconfigure is not
     * implemented.
     */
    @Rule({"301.5", "301.5c", "702.16d"})
    boolean canEquip(ObjectView equipment, Subject equipped, Board board) {
        return equipment.characteristics().types().subtypes().contains(ArtifactType.EQUIPMENT)
                && !equipment.characteristics().is(CardType.CREATURE)
                && equipped instanceof ObjectId id
                && !id.equals(equipment.id())
                && board.current(id)
                        .filter(object -> object.object().isPermanent()
                                && object.characteristics().is(CardType.CREATURE)
                                && !isProtected(object, equipment, board))
                        .isPresent();
    }

    private static List<Subject> common(List<Subject> first, List<Subject> second) {
        return first.stream().filter(second::contains).toList();
    }

    /** Returns whether an object has protection from another one. */
    @Rule({"702.16c", "702.16d"})
    boolean isProtected(ObjectView object, ObjectView other, Board board) {
        var context = queries.context(board, Frame.of(object));
        return object.characteristics()
                .keywords(KeywordAbility.Protection.class)
                .anyMatch(protection -> queries.matches(protection.quality(), other, context));
    }
}
