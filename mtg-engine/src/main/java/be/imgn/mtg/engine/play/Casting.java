package be.imgn.mtg.engine.play;

import be.imgn.inject.Inject;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Announcement;
import be.imgn.mtg.engine.state.ChosenMode;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PendingTrigger;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.AdditionalCost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** Lets players play lands, cast spells, activate abilities, and put triggered abilities on the stack. */
@GameScoped
final class Casting {
    private final GameState state;
    private final Table table;
    private final Queries queries;
    private final RuleEffects rules;
    private final Performer performer;
    private final Asker asker;
    private final Announcer announcer;
    private final Payments payments;
    private final Timing timing;

    @Inject
    Casting(Table table, Performer performer, Asker asker, Announcer announcer, Payments payments, Timing timing) {
        this.state = table.state();
        this.table = table;
        this.queries = table.queries();
        this.rules = table.rules();
        this.performer = performer;
        this.asker = asker;
        this.announcer = announcer;
        this.payments = payments;
        this.timing = timing;
    }

    /** Returns the lands that a player with priority can play now. */
    @Rule({"116.2a", "305.1", "305.2", "305.2b", "305.3"})
    List<PlayerAction.PlayLand> lands(PlayerId player) {
        return timing.isSorceryTime(player) && state.player(player).landsPlayed() < landPlays(player)
                ? playable(player)
                        .filter(card -> card.characteristics().is(CardType.LAND))
                        .map(card -> new PlayerAction.PlayLand(card.id()))
                        .toList()
                : List.of();
    }

    /**
     * Returns the cards that a player may play: those in their hand, and those that an effect lets them play from where
     * they are. The rules about when, and about how many lands, are the same for all of them.
     */
    @Rule({"305.1", "601.3", "701.18b"})
    private Stream<ObjectView> playable(PlayerId player) {
        var board = table.current();
        return Stream.concat(
                state.zone(Zone.HAND, player).stream().map(board::known),
                rules.playable(board, player).stream()
                        .flatMap(card -> board.current(card).stream())
                        .filter(card -> card.object().zone() != Zone.HAND)
                        .flatMap(card -> faceUp(card, player).stream()));
    }

    /**
     * Returns a card as it is once it is face up, which is how it is played. A card that was exiled face down can be
     * played only by a player who can look at it.
     */
    @Rule({"406.3a", "406.3b", "601.3e", "601.3f"})
    private Optional<ObjectView> faceUp(ObjectView card, PlayerId player) {
        if (!card.object().isFaceDown()) {
            return Optional.of(card);
        }
        var board = table.current();
        if (!card.object().announcement().memory().get(Memory.LOOKERS).contains(player)
                && !rules.mayLookAt(board, player, card.id())) {
            return Optional.empty();
        }
        var snapshot = state.snapshot();
        try {
            state.update(card.object().remembering(Memory.FACE_DOWN, false));
            return Optional.of(table.calculate().known(card.id()));
        } finally {
            snapshot.restore();
        }
    }

    /** Turns a card that was exiled face down face up, just before it is played. */
    @Rule("406.3a")
    private void turnFaceUp(ObjectId card) {
        state.object(card)
                .filter(GameObject::isFaceDown)
                .ifPresent(found -> state.update(found.remembering(Memory.FACE_DOWN, false)));
    }

    @Rule("305.2")
    private int landPlays(PlayerId player) {
        var board = table.current();
        return 1
                + rules.all(board).stream()
                        .mapToInt(rule -> {
                            var context = queries.context(board, rule.frame());
                            return rule.effect() instanceof Continuous.AdditionalLandPlays more
                                            && queries.players(more.players(), context)
                                                    .contains(player)
                                    ? queries.count(more.amount(), context)
                                    : 0;
                        })
                        .sum();
    }

    @Rule({"116.2a", "305.1", "305.4", "406.3a"})
    void playLand(PlayerId player, PlayerAction.PlayLand action) {
        require(lands(player).contains(action), player, action);
        turnFaceUp(action.card());
        performer.perform(new Action.Move(action.card(), Zone.BATTLEFIELD, Entry.under(player)));
        state.updatePlayer(player, playing -> playing.withLandsPlayed(playing.landsPlayed() + 1));
    }

    /**
     * Returns the cards that a player with priority can cast now, as far as it does not depend on costs and targets.
     */
    @Rule({"101.2", "117.1a", "205.4e", "304.1", "305.9", "601.3", "702.8a"})
    List<PlayerAction.Cast> spells(PlayerId player) {
        return playable(player)
                .filter(card -> !card.characteristics().is(CardType.LAND))
                .filter(card -> card.characteristics().is(CardType.INSTANT)
                        || card.characteristics().has(KeywordAbility.Simple.FLASH)
                        || timing.isSorceryTime(player))
                .filter(card -> !isLegendarySpell(card) || controlsLegend(player))
                .filter(card -> !rules.cantCast(table.current(), player, card, spellsCastThisTurn(player)))
                .map(card -> new PlayerAction.Cast(card.id()))
                .toList();
    }

    @Rule("601.2i")
    private int spellsCastThisTurn(PlayerId player) {
        return (int) state.historyOf(Period.THIS_TURN)
                .filter(event -> event instanceof GameEvent.SpellCast cast
                        && cast.spell().controller().equals(player))
                .count();
    }

    private static boolean isLegendarySpell(ObjectView card) {
        return card.characteristics().types().supertypes().contains(Supertype.LEGENDARY)
                && (card.characteristics().is(CardType.INSTANT)
                        || card.characteristics().is(CardType.SORCERY));
    }

    @Rule("205.4e")
    private boolean controlsLegend(PlayerId player) {
        return table.current().objects().stream()
                .anyMatch(object -> object.object().isPermanent()
                        && object.controller().equals(player)
                        && object.characteristics().types().supertypes().contains(Supertype.LEGENDARY)
                        && (object.characteristics().is(CardType.CREATURE)
                                || object.characteristics().is(CardType.PLANESWALKER)));
    }

    @Rule({"118.6", "406.3a", "601.2", "601.2a", "601.2f", "601.2i"})
    void cast(PlayerId player, PlayerAction.Cast action) {
        require(spells(player).contains(action), player, action);
        turnFaceUp(action.card());
        var from = table.current().known(action.card()).object().zone();
        performer.perform(new Action.Move(action.card(), Zone.STACK, Entry.under(player)));
        var spell = state.zone(Zone.STACK).getLast();
        update(
                spell,
                announcement -> announcement.with(announcement
                        .memory()
                        .with(Memory.CAST_BY, Optional.of(player))
                        .with(Memory.CAST_FROM, Optional.of(from))));
        if (!(table.current().known(spell).characteristics().cost() instanceof PrintedCost.Mana mana)) {
            throw new IllegalActionException(action + " has a cost that cannot be paid");
        }
        propose(
                spell,
                withAdditionalCosts(
                        new CostComponent.Mana(mana.cost()), table.current().known(spell)));
        announceTargets(spell);
        performer.announce(List.of(new GameEvent.SpellCast(table.current().known(spell))));
    }

    /**
     * Casts a card or a copy of one while a spell or ability resolves, at any time and whatever its type. Without
     * paying its mana cost, the player pays no mana for it besides what is added to it, and X is 0. If it can't be
     * cast, or if the player can't make the choices or pay for it, nothing happens.
     *
     * @return whether the spell was cast
     */
    @Rule({"107.3b", "118.9", "118.9d", "601.2", "601.2i", "608.2g", "707.12"})
    boolean castNow(PlayerId player, ObjectId card, SpellPayment payment) {
        var view = table.current().known(card);
        var characteristics = view.characteristics();
        var isPermanent = !characteristics.is(CardType.INSTANT) && !characteristics.is(CardType.SORCERY);
        if (view.object().nature() instanceof Nature.CardCopy && isPermanent) {
            throw new UnsupportedElementException(view.object().nature());
        }
        if (characteristics.is(CardType.LAND)
                || !(characteristics.cost() instanceof PrintedCost.Mana mana)
                || (isLegendarySpell(view) && !controlsLegend(player))
                || rules.cantCast(table.current(), player, view, spellsCastThisTurn(player))) {
            return false;
        }
        var cost = payment == SpellPayment.WITHOUT_MANA_COST ? new ManaCost(List.of()) : mana.cost();
        var snapshot = state.snapshot();
        try {
            performer.perform(new Action.Move(card, Zone.STACK, Entry.under(player)));
            var spell = state.zone(Zone.STACK).getLast();
            propose(
                    spell,
                    withAdditionalCosts(
                            new CostComponent.Mana(cost), table.current().known(spell)));
            announceTargets(spell);
            performer.announce(List.of(new GameEvent.SpellCast(table.current().known(spell))));
            return true;
        } catch (IllegalActionException _) {
            snapshot.restore();
            return false;
        }
    }

    /** Returns the mana cost of a spell with the costs that its text adds, which are not optional. */
    @Rule({"118.8", "601.2f"})
    private static List<CostComponent> withAdditionalCosts(CostComponent mana, ObjectView spell) {
        return Stream.concat(
                        Stream.of(mana),
                        spell.characteristics().abilities().stream()
                                .flatMap(held -> held.written() instanceof AdditionalCost additional
                                        ? additional.cost().components().stream()
                                        : Stream.empty()))
                .toList();
    }

    @Rule({"602.2", "602.2a", "602.2b"})
    void activate(PlayerId player, PlayerAction.Activate action) {
        if (!timing.activations(player).contains(action)) {
            throw new IllegalActionException("%s cannot activate this ability: %s"
                    .formatted(player, timing.obstacle(table.current().known(action.object()), action.ability())));
        }
        var ability = action.ability();
        if (Timing.isManaAbility(ability)) {
            payments.activateMana(player, action);
            return;
        }
        var nature = new Nature.StackAbility(
                action.object(),
                new Condition.Always(),
                ability.instructions(),
                List.of(),
                Nature.StackAbility.Kind.ACTIVATED);
        var onStack = state.create(nature, player, player, Zone.STACK).id();
        var frame = Frame.of(table.current().known(action.object())).by(player);
        update(onStack, _ -> Announcement.of(frame));
        var source = table.current().known(action.object());
        if (source.object().zone() == Zone.HAND) {
            performer.reveal(List.of(source), Optional.of(onStack));
        }
        propose(onStack, ability.cost().components());
        announceTargets(onStack);
        state.activated(action);
    }

    /** Makes the choices for a spell or activated ability, and pays its cost. */
    @Rule({"601.2b", "601.2c", "601.2f", "601.2g", "601.2h"})
    private void propose(ObjectId onStack, List<CostComponent> printed) {
        var player = table.current().known(onStack).controller();
        var costs = payments.announce(
                player, printed, Announcer.frame(table.current().known(onStack), List.of(), List.of()));
        if (Payments.hasX(costs)) {
            var x = definedX(onStack).orElseGet(() -> asker.number(player, Question.X));
            update(
                    onStack,
                    announcement ->
                            announcement.withX(x).with(announcement.memory().with(Memory.X_CHOSEN, true)));
        }
        var modes = announcer
                .choose(onStack)
                .orElseThrow(() -> new IllegalActionException("there are no legal targets for " + onStack));
        update(onStack, announcement -> announcement.withModes(modes));
        var frame = Announcer.frame(table.current().known(onStack), List.of(), List.of());
        var proposed = table.current().known(onStack);
        var total = proposed.object().nature() instanceof Nature.StackAbility
                ? SpellCosts.ofAbility(proposed, costs, table)
                : SpellCosts.total(proposed, withEntwine(costs, proposed, modes, player), table);
        var paid = proposed.object().nature() instanceof Nature.StackAbility
                ? payments.payToActivate(player, total, frame)
                : payments.pay(player, total, frame);
        update(
                onStack,
                announcement -> announcement
                        .withMoved(paid.moved())
                        .with(announcement.memory().with(Memory.SACRIFICED, paid.sacrificed())));
    }

    /**
     * Returns the value that the text of an ability gives to the X of its cost, which its controller then can't choose.
     */
    @Rule("107.3c")
    private Optional<Integer> definedX(ObjectId onStack) {
        var object = table.current().known(onStack);
        return object.object().nature() instanceof Nature.StackAbility ability
                        && ability.instructions() instanceof Instructions.Plain plain
                ? Resolver.definedX(
                        plain.effects(),
                        queries.context(table.current(), Announcer.frame(object, List.of(), List.of())))
                : Optional.empty();
    }

    /** Adds the entwine cost of a spell for which the player chose all modes instead of the number specified. */
    @Rule({"601.2b", "601.2f", "702.42a"})
    private List<CostComponent> withEntwine(
            List<CostComponent> costs, ObjectView spell, List<ChosenMode> modes, PlayerId player) {
        if (!announcer.isEntwined(spell, modes)) {
            return costs;
        }
        var entwine = announcer.entwine(spell).orElseThrow().cost().components();
        var frame = Announcer.frame(spell, List.of(), List.of());
        return Stream.concat(costs.stream(), payments.announce(player, entwine, frame).stream())
                .toList();
    }

    /** Announces what became a target, once for each spell or ability. */
    @Rule("115.1")
    private void announceTargets(ObjectId onStack) {
        var board = table.current();
        performer.announce(state.object(onStack).orElseThrow().announcement().modes().stream()
                .flatMap(mode -> mode.targets().stream())
                .flatMap(List::stream)
                .distinct()
                .flatMap(target -> target instanceof ObjectId object ? Stream.of(object) : Stream.empty())
                .<GameEvent>map(object -> new GameEvent.BecameTarget(board.known(object), board.known(onStack)))
                .toList());
    }

    private void update(ObjectId onStack, UnaryOperator<Announcement> change) {
        var object = state.object(onStack).orElseThrow();
        state.update(object.withAnnouncement(change.apply(object.announcement())));
    }

    private static void require(boolean allowed, PlayerId player, PlayerAction action) {
        if (!allowed) {
            throw new IllegalActionException("%s cannot do this now: %s".formatted(player, action));
        }
    }

    /**
     * Puts the abilities that triggered on the stack.
     *
     * @return whether there were any
     */
    @Rule({"603.3", "603.3b", "603.3d", "800.4d"})
    boolean putTriggers() {
        var pending = state.takePending();
        for (var player : state.playersFromActive()) {
            var own = pending.stream()
                    .filter(trigger -> trigger.frame().you().equals(player))
                    .toList();
            asker.order(player, Question.TRIGGER_ORDER, own).forEach(this::put);
        }
        return !pending.isEmpty();
    }

    @Rule({"603.3c", "603.3d"})
    private void put(PendingTrigger trigger) {
        var frame = trigger.frame();
        var ability = trigger.ability();
        var nature = new Nature.StackAbility(
                frame.source(),
                ability.condition(),
                ability.instructions(),
                frame.targets(),
                Nature.StackAbility.Kind.TRIGGERED);
        var onStack = state.create(nature, frame.you(), frame.you(), Zone.STACK).id();
        update(onStack, _ -> Announcement.of(frame));
        var modes = announcer.choose(onStack).filter(chosen -> !chosen.isEmpty());
        if (modes.isPresent()) {
            update(onStack, announcement -> announcement.withModes(modes.get()));
            announceTargets(onStack);
        } else {
            state.remove(table.current().known(onStack));
        }
    }
}
