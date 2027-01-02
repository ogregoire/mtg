package be.imgn.mtg.engine.play;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.query.Queries;
import be.imgn.mtg.engine.state.Announcement;
import be.imgn.mtg.engine.state.Change;
import be.imgn.mtg.engine.state.DelayedTrigger;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Lifetime;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.ResolvedEffect;
import be.imgn.mtg.engine.state.ResolvedRule;
import be.imgn.mtg.engine.state.Showing;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.state.Toss;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.CreatedToken;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Entering;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.LibraryOrder;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Skipped;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.event.TurnPeriodChoice;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.WordKind;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What each effect does. */
final class EffectHandlers {
    private EffectHandlers() {}

    @Provides
    @Rule({"120.1", "120.7"})
    @IntoMap(value = EffectHandler.class, key = "DealDamage")
    static EffectHandler dealDamage() {
        return EffectHandler.of(Effect.DealDamage.class, (effect, resolution) -> {
            var context = resolution.context();
            var damage = new ArrayList<Action>();
            for (var source : context.queries().objects(effect.source(), context)) {
                damage.addAll(damage(source, effect.damage(), resolution));
            }
            resolution.perform(damage);
        });
    }

    /** All the damage of one effect is dealt at the same time. A division was announced with the targets. */
    @Rule({"120.1", "601.2d", "608.2b"})
    private static List<Action> damage(ObjectView source, Damage damage, Resolution resolution) {
        var queries = resolution.context().queries();
        return switch (damage) {
            case Damage.To to -> {
                var amount = resolution.count(to.amount());
                yield queries.subjects(to.recipients(), resolution.context()).stream()
                        .<Action>map(recipient -> new Action.Damage(source, recipient, amount, false))
                        .toList();
            }
            case Damage.Divided divided -> {
                var division = resolution.memory().get(Memory.DIVISION);
                yield queries.subjects(divided.among(), resolution.context()).stream()
                        .<Action>map(recipient ->
                                new Action.Damage(source, recipient, division.getOrDefault(recipient, 0), false))
                        .toList();
            }
            case Damage.AllOf all ->
                all.damages().stream()
                        .flatMap(to -> damage(source, to, resolution).stream())
                        .toList();
        };
    }

    @Provides
    @Rule({"115.1", "115.7a"})
    @IntoMap(value = EffectHandler.class, key = "ChangeTarget")
    static EffectHandler changeTarget() {
        return EffectHandler.of(Effect.ChangeTarget.class, (effect, resolution) -> {
            for (var spell : resolution.objects(effect.spells())) {
                resolution
                        .resolver()
                        .announcer()
                        .changeTarget(spell, resolution.frame().you())
                        .stream()
                        .flatMap(target -> target instanceof ObjectId id ? Stream.of(id) : Stream.empty())
                        .map(resolution.context().board()::known)
                        .<GameEvent>map(target -> new GameEvent.BecameTarget(target, spell))
                        .forEach(event -> resolution.resolver().performer().announce(List.of(event)));
            }
        });
    }

    @Provides
    @Rule({"701.8a", "701.19c"})
    @IntoMap(value = EffectHandler.class, key = "Destroy")
    static EffectHandler destroy() {
        return EffectHandler.of(
                Effect.Destroy.class,
                (effect, resolution) -> resolution.perform(resolution.objects(effect.objects()).stream()
                        .map(object -> new Action.Destroy(object.id(), resolution.canBeRegenerated(object)))
                        .toList()));
    }

    /** The effect exists before the instructions are followed, so there is nothing left to do at this sentence. */
    @Provides
    @Rule({"608.2c", "614.17a", "701.19c"})
    @IntoMap(value = EffectHandler.class, key = "CantBeRegenerated")
    static EffectHandler cantBeRegenerated() {
        return EffectHandler.of(Effect.CantBeRegenerated.class, (effect, resolution) -> {});
    }

    /**
     * Exiles objects from wherever they are, and remembers which cards these instructions just exiled and which player
     * exiled each of them.
     */
    @Provides
    @Rule({"406.2", "406.3", "701.13a"})
    @IntoMap(value = EffectHandler.class, key = "Exile")
    static EffectHandler exile() {
        return EffectHandler.of(Effect.Exile.class, (effect, resolution) -> {
            var by = exilers(effect, resolution);
            resolution.exile(toExile(resolution.objects(effect.objects()), effect.exiling(), by), by);
        });
    }

    @Provides
    @Rule({"400.3", "401.4", "110.2a"})
    @IntoMap(value = EffectHandler.class, key = "Move")
    static EffectHandler move() {
        return EffectHandler.of(Effect.Move.class, (effect, resolution) -> resolution.move(moves(effect, resolution)));
    }

    /**
     * Returns who exiles each card: the player that the card names, if it names one. Where it names several, as in
     * "each player exiles the top card of their library", each of them exiles the card that they own. Where the card
     * names nobody, the controller of the spell or ability exiles.
     */
    @Rule({"400.3", "406.2", "608.2c"})
    private static Function<ObjectId, PlayerId> exilers(Effect.Exile effect, Resolution resolution) {
        var named = namedExiler(effect);
        if (named.isEmpty()) {
            return _ -> resolution.frame().you();
        }
        var players = resolution.players(named.get().player());
        if (players.size() == 1) {
            return _ -> players.getFirst();
        }
        var board = resolution.context().board();
        return card -> {
            var owner = board.known(card).object().owner();
            if (!players.contains(owner)) {
                throw new UnsupportedElementException(named.get());
            }
            return owner;
        };
    }

    /** Returns the player whom the card names as the one who exiles, if it names one. */
    static Optional<Exiling.By> namedExiler(Effect.Exile effect) {
        return effect.exiling().stream()
                .flatMap(how -> how instanceof Exiling.By by ? Stream.of(by) : Stream.empty())
                .findFirst();
    }

    @Provides
    @Rule({"101.4", "701.21a"})
    @IntoMap(value = EffectHandler.class, key = "Sacrifice")
    static EffectHandler sacrifice() {
        return EffectHandler.of(Effect.Sacrifice.class, (effect, resolution) -> {
            var chosen = new ArrayList<ObjectView>();
            for (var player : resolution.players(effect.players())) {
                chosen.addAll(sacrificed(effect.what(), player, resolution));
            }
            remember(Memory.SACRIFICED, chosen, resolution);
            resolution.perform(chosen.stream().map(EffectHandlers::toGraveyard).toList());
        });
    }

    /** Returns what a player sacrifices, which is only ever what that player controls. */
    @Rule("701.21a")
    private static List<ObjectView> sacrificed(Sacrificable what, PlayerId player, Resolution resolution) {
        var context = resolution.context();
        return switch (what) {
            case Sacrificable.PermanentsOfChoice(var quantity, var permanents) -> {
                var own = context.queries().all(new Objects(Zone.BATTLEFIELD, permanents), context).stream()
                        .filter(object -> object.controller().equals(player))
                        .toList();
                yield choose(resolution, player, Question.SACRIFICE, quantity, own);
            }
            case Selection.OfObjects permanents ->
                resolution.objects(permanents).stream()
                        .filter(object -> object.object().isPermanent()
                                && object.controller().equals(player))
                        .toList();
        };
    }

    @Provides
    @Rule("701.26a")
    @IntoMap(value = EffectHandler.class, key = "Tap")
    static EffectHandler tap() {
        return EffectHandler.of(
                Effect.Tap.class,
                (effect, resolution) -> resolution.perform(resolution.objects(effect.objects()).stream()
                        .map(object -> new Action.Tap(object.id()))
                        .toList()));
    }

    @Provides
    @Rule("701.26b")
    @IntoMap(value = EffectHandler.class, key = "Untap")
    static EffectHandler untap() {
        return EffectHandler.of(
                Effect.Untap.class,
                (effect, resolution) -> resolution.perform(resolution.objects(effect.objects()).stream()
                        .map(object -> new Action.Untap(object.id()))
                        .toList()));
    }

    /**
     * Attaches each Aura or Equipment to one object. One that can't be attached to it doesn't move, one that is already
     * attached to it stays as it is, and nothing happens to anything else. Fortifications are not implemented.
     */
    @Provides
    @Rule({"301.5b", "303.4j", "701.3a", "701.3b", "701.3c"})
    @IntoMap(value = EffectHandler.class, key = "Attach")
    static EffectHandler attach() {
        return EffectHandler.of(Effect.Attach.class, (effect, resolution) -> {
            var destinations = resolution.objects(effect.to());
            if (destinations.size() > 1) {
                throw new UnsupportedElementException(effect);
            }
            var board = resolution.context().board();
            var targeting = resolution.resolver().announcer().targeting();
            resolution.perform(destinations.stream()
                    .filter(destination -> destination.object().isPermanent())
                    .flatMap(destination -> resolution.objects(effect.objects()).stream()
                            .filter(attached -> attached.object().isPermanent()
                                    && !attached.object().status().attachedTo().equals(Optional.of(destination.id()))
                                    && canBeAttached(attached, destination, targeting, board))
                            .map(attached -> new Action.Attach(attached.id(), Optional.of(destination.id()))))
                    .toList());
        });
    }

    @Rule({"301.5", "301.6", "303.4j", "701.3b"})
    private static boolean canBeAttached(
            ObjectView attached, ObjectView destination, Targeting targeting, Board board) {
        var subtypes = attached.characteristics().types().subtypes();
        if (subtypes.contains(ArtifactType.FORTIFICATION)) {
            throw new UnsupportedElementException(ArtifactType.FORTIFICATION);
        }
        if (subtypes.contains(ArtifactType.EQUIPMENT)) {
            return targeting.canEquip(attached, destination.id(), board);
        }
        return subtypes.contains(EnchantmentType.AURA)
                && targeting.enchantable(attached, board).contains(destination.id());
    }

    /**
     * Each of the two controllers gains control of the permanent of the other, with no end. Nothing happens unless both
     * permanents are on the battlefield, or if one player controls both.
     */
    @Provides
    @Rule({"611.2a", "613.1b", "701.12a", "701.12b"})
    @IntoMap(value = EffectHandler.class, key = "ExchangeControl")
    static EffectHandler exchangeControl() {
        return EffectHandler.of(Effect.ExchangeControl.class, (effect, resolution) -> {
            var context = resolution.context();
            if (context.queries().subjects(effect.objects(), context).size() > 2) {
                throw new UnsupportedElementException(effect);
            }
            var permanents = resolution.objects(effect.objects()).stream()
                    .filter(object -> object.object().isPermanent())
                    .toList();
            if (permanents.size() != 2
                    || permanents
                            .getFirst()
                            .controller()
                            .equals(permanents.getLast().controller())) {
                return;
            }
            var timestamp = resolution.state().nextTimestamp();
            var lifetime = new Lifetime(Duration.Fixed.INDEFINITE, resolution.lasting());
            for (var permanent : permanents) {
                var other = permanent.equals(permanents.getFirst()) ? permanents.getLast() : permanents.getFirst();
                resolution
                        .state()
                        .start(new ResolvedEffect(
                                timestamp,
                                Set.of(permanent.id()),
                                List.of(new Change.SetController(other.controller())),
                                lifetime));
            }
            resolution.resolver().performer().settle();
        });
    }

    /** Only Equipment can be unattached. */
    @Provides
    @Rule("701.3d")
    @IntoMap(value = EffectHandler.class, key = "Unattach")
    static EffectHandler unattach() {
        return EffectHandler.of(Effect.Unattach.class, (effect, resolution) -> {
            var attached = resolution.objects(effect.objects()).stream()
                    .filter(object -> object.object().isPermanent()
                            && object.object().status().attachedTo().isPresent())
                    .toList();
            attached.stream()
                    .filter(object ->
                            !object.characteristics().types().subtypes().contains(ArtifactType.EQUIPMENT))
                    .findFirst()
                    .ifPresent(other -> {
                        throw new UnsupportedElementException(effect);
                    });
            resolution.perform(attached.stream()
                    .map(object -> new Action.Attach(object.id(), Optional.empty()))
                    .toList());
        });
    }

    @Provides
    @Rule({"101.2", "701.6a"})
    @IntoMap(value = EffectHandler.class, key = "Counter")
    static EffectHandler counter() {
        return EffectHandler.of(
                Effect.Counter.class,
                (effect, resolution) -> resolution.perform(resolution.objects(effect.objects()).stream()
                        .filter(object -> object.object().zone() == Zone.STACK)
                        .filter(object -> canBeCountered(object, resolution))
                        .map(object -> new Action.Counter(object.id()))
                        .toList()));
    }

    /** The counters were distributed as the targets were chosen. A target that is illegal by now gets none. */
    @Provides
    @Rule({"122.6", "601.2d", "608.2b"})
    @IntoMap(value = EffectHandler.class, key = "DistributeCounters")
    static EffectHandler distributeCounters() {
        return EffectHandler.of(Effect.DistributeCounters.class, (effect, resolution) -> {
            var division = resolution.memory().get(Memory.DIVISION);
            resolution.perform(resolution.objects(effect.among()).stream()
                    .map(object ->
                            new Action.PutCounters(object.id(), effect.kind(), division.getOrDefault(object.id(), 0)))
                    .toList());
        });
    }

    @Provides
    @Rule("122.6")
    @IntoMap(value = EffectHandler.class, key = "PutCounters")
    static EffectHandler putCounters() {
        return EffectHandler.of(Effect.PutCounters.class, (effect, resolution) -> {
            var count = resolution.count(effect.amount());
            resolution.perform(resolution.objects(effect.objects()).stream()
                    .map(object -> new Action.PutCounters(object.id(), effect.kind(), count))
                    .toList());
        });
    }

    /** An object loses at most the counters that it has. Nothing says who would choose a kind that is not named. */
    @Provides
    @Rule("122.1")
    @IntoMap(value = EffectHandler.class, key = "RemoveCounters")
    static EffectHandler removeCounters() {
        return EffectHandler.of(Effect.RemoveCounters.class, (effect, resolution) -> {
            if (effect.kind() instanceof CounterKind.AnyKind) {
                throw new UnsupportedElementException(effect);
            }
            var removals = resolution.objects(effect.objects()).stream()
                    .map(object -> new Action.RemoveCounters(
                            object.id(),
                            effect.kind(),
                            Math.min(
                                    Queries.counters(effect.kind(), object),
                                    switch (effect.amount()) {
                                        case Removed.All _ -> Queries.counters(effect.kind(), object);
                                        case Amount amount -> resolution.count(amount);
                                    })))
                    .filter(removal -> removal.count() > 0)
                    .toList();
            resolution.perform(removals);
            var removed =
                    removals.stream().mapToInt(Action.RemoveCounters::count).sum();
            var memory = resolution.memory();
            resolution.remember(memory.with(Memory.REMOVED_COUNTERS, memory.get(Memory.REMOVED_COUNTERS) + removed));
        });
    }

    @Provides
    @Rule({"121.2", "121.2c"})
    @IntoMap(value = EffectHandler.class, key = "Draw")
    static EffectHandler draw() {
        return EffectHandler.of(Effect.Draw.class, (effect, resolution) -> {
            var amount = resolution.count(effect.amount());
            for (var player : resolution.players(effect.players())) {
                for (var i = 0; i < amount; i++) {
                    resolution.perform(List.of(new Action.Draw(player)));
                }
            }
        });
    }

    /** Only cards are discarded, whatever else lies in a hand. */
    @Provides
    @Rule({"101.4", "701.9a", "701.9b", "108.2b", "111.7"})
    @IntoMap(value = EffectHandler.class, key = "Discard")
    static EffectHandler discard() {
        return EffectHandler.of(Effect.Discard.class, (effect, resolution) -> {
            var chosen = new ArrayList<ObjectView>();
            for (var player : resolution.players(effect.players())) {
                // A token or a copy that lies in the hand until it ceases to exist is not a card (rules 108.2b, 111.7)
                var hand = resolution.state().zone(Zone.HAND, player).stream()
                        .map(resolution.context().board()::known)
                        .filter(card -> !card.object().isCeasingToExist())
                        .toList();
                chosen.addAll(
                        switch (effect.what()) {
                            case Discarded.CardsOfChoice(var amount) ->
                                choose(resolution, player, Question.DISCARD, amount, hand);
                            case Discarded.CardsAtRandom(var amount) ->
                                atRandom(resolution, resolution.count(amount), hand);
                            case Selection.OfObjects cards ->
                                resolution.objects(cards).stream()
                                        .filter(card -> card.object().owner().equals(player)
                                                && !card.object().isCeasingToExist())
                                        .toList();
                        });
            }
            resolution.perform(
                    chosen.stream().map(card -> new Action.Discard(card.id())).toList());
        });
    }

    @Provides
    @Rule("119.3")
    @IntoMap(value = EffectHandler.class, key = "GainLife")
    static EffectHandler gainLife() {
        return EffectHandler.of(Effect.GainLife.class, (effect, resolution) -> {
            var amount = resolution.count(effect.amount());
            resolution.perform(resolution.players(effect.players()).stream()
                    .map(player -> new Action.GainLife(player, amount))
                    .toList());
        });
    }

    @Provides
    @Rule("119.3")
    @IntoMap(value = EffectHandler.class, key = "LoseLife")
    static EffectHandler loseLife() {
        return EffectHandler.of(Effect.LoseLife.class, (effect, resolution) -> {
            var amount = resolution.count(effect.amount());
            resolution.perform(resolution.players(effect.players()).stream()
                    .map(player -> new Action.LoseLife(player, amount))
                    .toList());
        });
    }

    @Provides
    @Rule({"106.4", "106.5"})
    @IntoMap(value = EffectHandler.class, key = "AddMana")
    static EffectHandler addMana() {
        return EffectHandler.of(Effect.AddMana.class, (effect, resolution) -> {
            for (var player : resolution.players(effect.player())) {
                addTo(player, ManaProduction.of(effect.mana(), player, resolution), resolution);
            }
        });
    }

    private static void addTo(PlayerId player, List<ManaType> added, Resolution resolution) {
        if (!added.isEmpty()) {
            resolution.state().updatePlayer(player, adding -> {
                var mana = new LinkedHashMap<>(adding.mana());
                added.forEach(type -> mana.merge(type, 1, Integer::sum));
                return adding.withMana(mana);
            });
        }
    }

    /**
     * A step or phase that has started can no longer be skipped. Of the steps, only the upkeep and draw steps can be
     * skipped, and of the phases, only the main phases and the combat phase: the others are not implemented.
     */
    @Provides
    @Rule({"500.11", "614.10", "614.10a"})
    @IntoMap(value = EffectHandler.class, key = "Skip")
    static EffectHandler skip() {
        return EffectHandler.of(Effect.Skip.class, (effect, resolution) -> {
            var part = switch (effect.what()) {
                case Skipped.Next next -> Optional.of(next.part());
                case Skipped.EachThisTurn each ->
                    switch (each.part()) {
                        case TurnPeriod named -> Optional.of(named);
                        case TurnPeriodChoice.ChosenStepOrPhase _ ->
                            resolution.memory().get(Memory.CHOSEN_STEP_OR_PHASE);
                    };
            };
            if (part.filter(skipped -> !canBeSkipped(skipped)).isPresent()) {
                throw new UnsupportedElementException(effect);
            }
            var eachThisTurn = effect.what() instanceof Skipped.EachThisTurn;
            part.ifPresent(skipped -> resolution
                    .players(effect.players())
                    .forEach(player -> resolution.state().skip(player, skipped, eachThisTurn)));
        });
    }

    private static boolean canBeSkipped(TurnPeriod part) {
        return switch (part) {
            case TurnPeriod.Step step -> step.step() == TurnPart.UPKEEP || step.step() == TurnPart.DRAW;
            case TurnPeriod.Phase phase -> phase.phase() != Phase.BEGINNING && phase.phase() != Phase.ENDING;
            case TurnPeriod.MainPhase _ -> true;
        };
    }

    /** Outside a main phase there is no main phase to add the phases after. */
    @Provides
    @Rule({"500.8", "505.1"})
    @IntoMap(value = EffectHandler.class, key = "AddPhases")
    static EffectHandler addPhases() {
        return EffectHandler.of(Effect.AddPhases.class, (effect, resolution) -> {
            var turn = resolution.state().turn();
            var isAfterThisPhase = switch (effect.after()) {
                case THIS_MAIN_PHASE ->
                    turn.part().phase() == Phase.PRECOMBAT_MAIN || turn.part().phase() == Phase.POSTCOMBAT_MAIN;
            };
            if (isAfterThisPhase) {
                resolution
                        .state()
                        .setTurn(turn.before(Stream.concat(effect.phases().stream(), turn.coming().stream())
                                .toList()));
            }
        });
    }

    @Provides
    @Rule({"111.2", "701.7a"})
    @IntoMap(value = EffectHandler.class, key = "CreateTokens")
    static EffectHandler createTokens() {
        return EffectHandler.of(Effect.CreateTokens.class, (effect, resolution) -> {
            var amount = resolution.count(effect.amount());
            var token = token(effect, resolution);
            if (token.isEmpty()) {
                return;
            }
            var happened = resolution.perform(resolution.players(effect.players()).stream()
                    .flatMap(player -> Stream.generate(() -> new Action.Create(token.get(), Entry.under(player)))
                            .limit(amount))
                    .toList());
            var created = Stream.concat(resolution.memory().get(Memory.CREATED).stream(), happened.created().stream())
                    .toList();
            resolution.remember(resolution.memory().with(Memory.CREATED, created));
        });
    }

    /** A token whose size is X/X is created with the value that X has then, as if those numbers were printed. */
    @Rule({"107.3", "111.3", "608.2h"})
    private static TokenDefinition sized(TokenDefinition token, int x) {
        if (!(token.stats() instanceof Stats.Creature(var power, var toughness))) {
            return token;
        }
        UnaryOperator<PrintedNumber> value =
                number -> number instanceof PrintedNumber.X ? new PrintedNumber.Fixed(x) : number;
        return new TokenDefinition(
                token.name(),
                token.colors(),
                token.types(),
                new Stats.Creature(value.apply(power), value.apply(toughness)),
                token.abilities());
    }

    /**
     * Returns what the tokens are. A copy has the copiable values that its original has now, or last had; without an
     * original, no token is created.
     */
    @Rule({"111.3", "608.2h", "707.2", "707.2b"})
    private static Optional<Nature> token(Effect.CreateTokens effect, Resolution resolution) {
        return switch (effect.token()) {
            case TokenDefinition definition ->
                Optional.of(
                        new Nature.Token(sized(definition, resolution.frame().x())));
            case CreatedToken.CopyOf copy -> {
                var context = resolution.context();
                var originals = context.queries().objects(copy.original(), context);
                if (originals.size() > 1) {
                    throw new UnsupportedElementException(effect);
                }
                yield originals.stream().findFirst().map(original -> new Nature.TokenCopy(original.copiable()));
            }
        };
    }

    /**
     * Creates a copy of each card, in the zone that the card is in. Its controller owns it. Copying a spell or an
     * ability on the stack is not implemented.
     */
    @Provides
    @Rule({"707.2", "707.2b", "707.12"})
    @IntoMap(value = EffectHandler.class, key = "Copy")
    static EffectHandler copy() {
        return EffectHandler.of(Effect.Copy.class, (effect, resolution) -> {
            var you = resolution.context().frame().you();
            var copies = new ArrayList<ObjectId>();
            for (var original : resolution.objects(effect.objects())) {
                var zone = original.object().zone();
                if (zone == Zone.STACK || zone == Zone.BATTLEFIELD) {
                    throw new UnsupportedElementException(effect);
                }
                var copy = resolution.state().create(new Nature.CardCopy(original.copiable()), you, you, zone);
                copies.add(copy.id());
            }
            resolution.remember(resolution.memory().with(Memory.COPIES, copies));
        });
    }

    /** Each spell is cast at once, if it can be: no player receives priority in between. */
    @Provides
    @Rule({"601.2", "608.2g", "707.12"})
    @IntoMap(value = EffectHandler.class, key = "Cast")
    static EffectHandler cast() {
        return EffectHandler.of(Effect.Cast.class, (effect, resolution) -> {
            var spells = resolution.objects(effect.spells());
            for (var player : resolution.players(effect.player())) {
                for (var spell : spells) {
                    resolution.resolver().payments().casting().castNow(player, spell.id(), effect.payment());
                }
            }
        });
    }

    /** What X is was read before the instructions that this definition stands with were followed. */
    @Provides
    @Rule("107.3c")
    @IntoMap(value = EffectHandler.class, key = "XIs")
    static EffectHandler xIs() {
        return EffectHandler.of(Effect.XIs.class, (effect, resolution) -> {});
    }

    @Provides
    @Rule({"611.2", "611.2b"})
    @IntoMap(value = EffectHandler.class, key = "Apply")
    static EffectHandler apply() {
        return EffectHandler.of(Effect.Apply.class, (effect, resolution) -> {
            var context = resolution.context();
            if (effect.duration() instanceof Duration.AsLongAs duration
                    && !context.queries().holds(duration.condition(), context)) {
                return;
            }
            var lifetime = new Lifetime(effect.duration(), resolution.lasting());
            switch (effect.effect()) {
                case Continuous.Modify modify -> start(modify, lifetime, resolution);
                case Continuous.Replace replace -> start(replace, remaining(replace.uses()), lifetime, resolution);
                case Continuous.Prevent prevention ->
                    start(prevention, remaining(prevention, resolution), lifetime, resolution);
                default -> start(effect.effect(), ResolvedRule.UNLIMITED, lifetime, resolution);
            }
            resolution.resolver().performer().settle();
        });
    }

    @Provides
    @Rule("603.7a")
    @IntoMap(value = EffectHandler.class, key = "Delay")
    static EffectHandler delay() {
        return EffectHandler.of(Effect.Delay.class, (effect, resolution) -> {
            resolution.fixSubjects();
            resolution.state().delay(new DelayedTrigger(resolution.lasting(), effect.ability(), uses(effect)));
        });
    }

    /** A player who could not do it, because it is about spells or originals that do not exist, is not asked. */
    @Provides
    @Rule("608.2d")
    @IntoMap(value = EffectHandler.class, key = "May")
    static EffectHandler may() {
        return EffectHandler.of(Effect.May.class, (effect, resolution) -> {
            if (castsNothing(effect.effects(), resolution) || copiesNothing(effect.effects(), resolution)) {
                return;
            }
            if (castsOneOfSeveralCopies(effect.effects(), resolution)) {
                throw new UnsupportedElementException("a choice for each of several copies: " + effect);
            }
            var asker = resolution.resolver().asker();
            var willing = resolution.players(effect.player()).stream()
                    .filter(player -> asker.confirm(player, Question.MAY))
                    .<Subject>map(player -> player)
                    .toList();
            if (!willing.isEmpty()) {
                var before = resolution.memory().get(Memory.CURRENT);
                resolution.remember(resolution.memory().with(Memory.CURRENT, willing));
                resolution.follow(effect.effects());
                resolution.remember(resolution.memory().with(Memory.CURRENT, before));
            }
        });
    }

    /**
     * Returns whether what a player may do begins with casting the copy or the cards that the instructions were to
     * make, find, reveal, look at or let a player choose, when there is none. Casting nothing is impossible, so the
     * player can't choose it.
     */
    @Rule({"608.2d", "707.12"})
    private static boolean castsNothing(List<Effect> effects, Resolution resolution) {
        return !effects.isEmpty()
                && effects.getFirst() instanceof Effect.Cast cast
                && switch (cast.spells()) {
                    case Selection.TheCopy _,
                            Selection.Found _,
                            Selection.Revealed _,
                            Selection.LookedAt _,
                            Selection.ChosenCards _ ->
                        resolution.objects(cast.spells()).isEmpty();
                    default -> false;
                };
    }

    /**
     * Returns whether what a player may do is to cast copies of which there are several: the player then chooses for
     * each copy whether to cast it, which one question can't say.
     */
    @Rule("707.12a")
    private static boolean castsOneOfSeveralCopies(List<Effect> effects, Resolution resolution) {
        return effects.stream()
                .anyMatch(effect -> effect instanceof Effect.Cast cast
                        && cast.spells() instanceof Selection.TheCopy
                        && resolution.objects(cast.spells()).size() > 1);
    }

    /**
     * Returns whether what a player may do begins with copying something that does not exist, as in "you may copy the
     * exiled card" when no card was exiled. Copying nothing is impossible, so the player can't choose it.
     */
    @Rule({"608.2d", "707.12"})
    private static boolean copiesNothing(List<Effect> effects, Resolution resolution) {
        return !effects.isEmpty()
                && effects.getFirst() instanceof Effect.Copy copy
                && resolution.objects(copy.objects()).isEmpty();
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = EffectHandler.class, key = "If")
    static EffectHandler ifTrue() {
        return EffectHandler.of(Effect.If.class, (effect, resolution) -> {
            if (isAboutNothing(effect.condition(), resolution)) {
                return;
            }
            resolution.follow(holds(effect.condition(), resolution) ? effect.then() : effect.otherwise());
        });
    }

    /**
     * Returns whether a condition is about a card that the instructions were to find, reveal, look at or let a player
     * choose, when there was no such card. Then "if that card" is neither true nor false, and nothing happens.
     */
    @Rule("608.2c")
    private static boolean isAboutNothing(Condition condition, Resolution resolution) {
        return condition instanceof Condition.Matches matches
                && switch (matches.object()) {
                    case Selection.Found _, Selection.Revealed _, Selection.LookedAt _, Selection.ChosenCards _ ->
                        resolution.objects(matches.object()).isEmpty();
                    default -> false;
                };
    }

    @Rule("603.7b")
    private static Uses uses(Effect.Delay effect) {
        return switch (effect.duration()) {
            case Duration.None _ -> Uses.ONCE;
            case Duration.Fixed.UNTIL_END_OF_TURN -> Uses.ALWAYS;
            case Duration.Fixed.INDEFINITE -> throw new UnsupportedElementException(effect);
            case Duration.AsLongAs _ -> throw new UnsupportedElementException(effect);
        };
    }

    /** The next time each permanent would be destroyed this turn, it is regenerated instead. */
    @Provides
    @Rule({"701.19a", "701.19b"})
    @IntoMap(value = EffectHandler.class, key = "Regenerate")
    static EffectHandler regenerate() {
        return EffectHandler.of(
                Effect.Regenerate.class,
                (effect, resolution) -> resolution.follow(List.of(new Effect.Apply(
                        new Continuous.Replace(
                                new EventPattern.Destruction(ObjectFilter.among(effect.objects())),
                                new Replacement.Regenerate(),
                                Uses.ONCE),
                        Duration.Fixed.UNTIL_END_OF_TURN))));
    }

    /** Returns whether a condition is true, after the players that it lets pay or choose did or did not. */
    @Rule({"118.12", "118.12a", "608.2d"})
    private static boolean holds(Condition condition, Resolution resolution) {
        return switch (condition) {
            case Condition.Pays pays -> pays(pays, resolution);
            case Condition.MustPay must -> mustPay(must, resolution);
            case Condition.Unless unless -> !holds(unless.condition(), resolution);
            case Condition.AnyOf any -> any.conditions().stream().anyMatch(part -> holds(part, resolution));
            case Condition.ChoosesToStop stop ->
                resolution.players(stop.player()).stream()
                        .anyMatch(player -> resolution.resolver().asker().confirm(player, Question.STOP));
            case Condition.Tied tie -> tied(tie, resolution);
            default -> resolution.context().queries().holds(condition, resolution.context());
        };
    }

    /** While cards are tied, the players who exiled them are "the tied players" of the instructions that follow. */
    @Rule("608.2c")
    private static boolean tied(Condition.Tied tie, Resolution resolution) {
        var cards = Queries.tied(tie, resolution.context());
        if (cards.size() < 2) {
            return false;
        }
        var exilers = resolution.memory().get(Memory.EXILERS);
        resolution.remember(resolution
                .memory()
                .with(
                        Memory.TIED,
                        cards.stream()
                                .map(ObjectView::id)
                                .filter(exilers::containsKey)
                                .map(exilers::get)
                                .distinct()
                                .toList()));
        return true;
    }

    @Rule({"118.12", "118.12a"})
    private static boolean pays(Condition.Pays payment, Resolution resolution) {
        var players = resolution.players(payment.player());
        if (players.size() > 1 && !(payment.player() instanceof Selection.AnyOf)) {
            throw new UnsupportedElementException(payment);
        }
        for (var player : players) {
            var paid = resolution.resolver().payments().offer(player, payment.cost(), resolution.frame());
            if (paid.isPresent()) {
                if (paid.get().x() != resolution.frame().x()) {
                    resolution.chooseX(paid.get().x());
                }
                resolution.found(paid.get().moved());
                resolution.remember(
                        resolution.memory().with(Memory.SACRIFICED, paid.get().sacrificed()));
                return true;
            }
        }
        return false;
    }

    /** A player who is told to pay a cost pays it if able. Whether the player started to pay is what matters. */
    @Rule({"118.3", "118.12"})
    private static boolean mustPay(Condition.MustPay payment, Resolution resolution) {
        var players = resolution.players(payment.player());
        if (players.size() != 1) {
            throw new UnsupportedElementException(payment);
        }
        var paid = resolution.resolver().payments().demand(players.getFirst(), payment.cost(), resolution.frame());
        paid.ifPresent(done -> {
            resolution.found(done.moved());
            resolution.remember(resolution.memory().with(Memory.SACRIFICED, done.sacrificed()));
        });
        return paid.isPresent();
    }

    @Provides
    @Rule({"701.17a", "701.17b"})
    @IntoMap(value = EffectHandler.class, key = "Mill")
    static EffectHandler mill() {
        return EffectHandler.of(Effect.Mill.class, (effect, resolution) -> {
            var amount = resolution.count(effect.amount());
            resolution.perform(resolution.players(effect.players()).stream()
                    .flatMap(player -> resolution.state().zone(Zone.LIBRARY, player).stream()
                            .limit(amount)
                            .map(card -> new Action.Move(card, Zone.GRAVEYARD, Entry.under(player))))
                    .toList());
        });
    }

    @Provides
    @Rule({"701.23a", "701.23b", "701.23d"})
    @IntoMap(value = EffectHandler.class, key = "Search")
    static EffectHandler search() {
        return EffectHandler.of(Effect.Search.class, (effect, resolution) -> {
            var searcher = resolution.players(effect.player()).getFirst();
            var found = new ArrayList<ObjectId>();
            for (var owner : resolution.players(effect.zone().player())) {
                var context = resolution.context();
                var library = resolution.state().zone(Zone.LIBRARY, owner);
                library.forEach(card -> resolution.state().show(new Showing(card, Set.of(searcher), Optional.empty())));
                var cards = library.stream()
                        .map(context.board()::known)
                        .filter(card -> context.queries().matches(effect.cards(), card, context))
                        .toList();
                var mustFind = effect.cards() instanceof ObjectFilter.Any;
                var minimum = mustFind ? Math.min(cards.size(), Quantities.minimum(effect.quantity(), context)) : 0;
                var maximum = Math.min(cards.size(), Quantities.maximum(effect.quantity(), context));
                resolution.resolver().asker().choose(searcher, Question.SEARCH, minimum, maximum, cards).stream()
                        .map(ObjectView::id)
                        .forEach(found::add);
            }
            resolution.remember(resolution.memory().with(Memory.FOUND, found));
        });
    }

    /** Players shuffle cards into their own library, which is shuffled even if no card is put into it. */
    @Provides
    @Rule({"400.3", "701.24c", "701.24d"})
    @IntoMap(value = EffectHandler.class, key = "ShuffleInto")
    static EffectHandler shuffleInto() {
        return EffectHandler.of(Effect.ShuffleInto.class, (effect, resolution) -> {
            var players = resolution.players(effect.players());
            if (!players.equals(resolution.players(effect.library().player()))) {
                throw new UnsupportedElementException(effect);
            }
            var cards = resolution.objects(effect.cards());
            if (cards.stream().anyMatch(card -> !players.contains(card.object().owner()))) {
                throw new UnsupportedElementException(effect);
            }
            resolution.perform(cards.stream()
                    .map(card -> new Action.Move(
                            card.id(), Zone.LIBRARY, Entry.under(card.object().owner())))
                    .toList());
            players.forEach(player -> shuffle(player, resolution));
            resolution
                    .resolver()
                    .performer()
                    .announce(players.stream()
                            .<GameEvent>map(player -> new GameEvent.Shuffle(
                                    player, resolution.state().cause()))
                            .toList());
        });
    }

    @Provides
    @Rule("701.24a")
    @IntoMap(value = EffectHandler.class, key = "Shuffle")
    static EffectHandler shuffle() {
        return EffectHandler.of(Effect.Shuffle.class, (effect, resolution) -> {
            var players = resolution.players(effect.players());
            players.forEach(player -> shuffle(player, resolution));
            resolution
                    .resolver()
                    .performer()
                    .announce(players.stream()
                            .<GameEvent>map(player -> new GameEvent.Shuffle(
                                    player, resolution.state().cause()))
                            .toList());
        });
    }

    /** Shuffles a library. The cards that players saw in it become new objects, except those that a search found. */
    @Rule({"701.20d", "701.20e", "701.24a", "701.24b"})
    private static void shuffle(PlayerId player, Resolution resolution) {
        var state = resolution.state();
        state.shuffle(player);
        var board = resolution.context().board();
        var found = resolution.memory().get(Memory.FOUND);
        var seen = state.showings().stream().map(Showing::card).collect(Collectors.toSet());
        state.zone(Zone.LIBRARY, player).stream()
                .filter(card -> seen.contains(card) && !found.contains(card))
                .map(board::known)
                .toList()
                .forEach(state::renew);
    }

    @Provides
    @Rule("701.20a")
    @IntoMap(value = EffectHandler.class, key = "Reveal")
    static EffectHandler reveal() {
        return EffectHandler.of(Effect.Reveal.class, (effect, resolution) -> {
            var cards = resolution.objects(effect.cards());
            resolution.players(effect.player());
            resolution.resolver().performer().reveal(cards, Optional.empty());
            remember(Memory.REVEALED, cards, resolution);
            remember(Memory.LAST_REVEALED, lastRevealed(effect.cards(), cards, resolution), resolution);
        });
    }

    /**
     * Returns the cards that ended a revealing "until": those of the kind that was looked for. A library without such a
     * card has none, and neither has any other revealing.
     */
    @Rule({"608.2c", "701.20a"})
    private static List<ObjectView> lastRevealed(
            Selection.OfObjects described, List<ObjectView> cards, Resolution resolution) {
        var context = resolution.context();
        return described instanceof Selection.TopUntil until
                ? cards.stream()
                        .filter(card -> context.queries().matches(until.card(), card, context))
                        .toList()
                : List.of();
    }

    @Provides
    @Rule("701.20e")
    @IntoMap(value = EffectHandler.class, key = "Look")
    static EffectHandler look() {
        return EffectHandler.of(Effect.Look.class, (effect, resolution) -> {
            var cards = resolution.objects(effect.cards());
            for (var player : resolution.players(effect.player())) {
                resolution.resolver().performer().look(player, cards);
            }
            remember(Memory.LOOKED_AT, cards, resolution);
        });
    }

    @Provides
    @Rule("608.2d")
    @IntoMap(value = EffectHandler.class, key = "ChooseCards")
    static EffectHandler chooseCards() {
        return EffectHandler.of(Effect.ChooseCards.class, (effect, resolution) -> {
            var context = resolution.context();
            var cards = resolution.objects(effect.among()).stream()
                    .filter(card -> context.queries().matches(effect.cards(), card, context))
                    .toList();
            for (var player : resolution.players(effect.player())) {
                var chosen = choose(resolution, player, Question.OBJECTS, effect.quantity(), cards);
                remember(Memory.CHOSEN_CARDS, chosen, resolution);
            }
        });
    }

    @Provides
    @Rule("105.4")
    @IntoMap(value = EffectHandler.class, key = "ChooseColor")
    static EffectHandler chooseColor() {
        return EffectHandler.of(Effect.ChooseColor.class, EffectHandlers::chooseValue);
    }

    @Provides
    @Rule("205.3m")
    @IntoMap(value = EffectHandler.class, key = "ChooseCreatureType")
    static EffectHandler chooseCreatureType() {
        return EffectHandler.of(Effect.ChooseCreatureType.class, EffectHandlers::chooseValue);
    }

    @Provides
    @Rule("201.4")
    @IntoMap(value = EffectHandler.class, key = "ChooseCardName")
    static EffectHandler chooseCardName() {
        return EffectHandler.of(Effect.ChooseCardName.class, EffectHandlers::chooseValue);
    }

    @Provides
    @Rule("608.2d")
    @IntoMap(value = EffectHandler.class, key = "ChooseStepOrPhase")
    static EffectHandler chooseStepOrPhase() {
        return EffectHandler.of(Effect.ChooseStepOrPhase.class, EffectHandlers::chooseValue);
    }

    @Rule("608.2d")
    private static void chooseValue(Effect.ChooseValue effect, Resolution resolution) {
        for (var player : resolution.players(effect.player())) {
            resolution.remember(chosen(effect, player, resolution.resolver().asker(), resolution.memory()));
        }
    }

    @Provides
    @Rule("609.7a")
    @IntoMap(value = EffectHandler.class, key = "ChooseSource")
    static EffectHandler chooseSource() {
        return EffectHandler.of(Effect.ChooseSource.class, (effect, resolution) -> {
            var context = resolution.context();
            var sources = DamageSources.of(context.board()).stream()
                    .filter(source -> context.queries().matches(effect.sources(), source, context))
                    .toList();
            for (var player : resolution.players(effect.player())) {
                var chosen = choose(resolution, player, Question.SOURCE, Amount.of(1), sources);
                resolution.remember(resolution
                        .memory()
                        .with(
                                Memory.SOURCES,
                                chosen.stream().map(ObjectView::id).toList())
                        .with(Memory.KIND_OF_SOURCE, Optional.of(effect.sources())));
            }
        });
    }

    /** Lets a player choose a value, and returns the memory with it. */
    @Rule({"105.4", "201.4", "205.3m", "607.2d"})
    static Memory chosen(Effect.ChooseValue effect, PlayerId player, Asker asker, Memory memory) {
        return switch (effect) {
            case Effect.ChooseColor _ ->
                memory.with(
                        Memory.CHOSEN_COLOR,
                        Optional.of(asker.chooseOne(player, Question.COLOR, List.of(Color.values()))));
            case Effect.ChooseCreatureType _ ->
                memory.with(
                        Memory.CHOSEN_CREATURE_TYPE,
                        Optional.of(asker.chooseOne(player, Question.CREATURE_TYPE, List.of(CreatureType.values()))));
            case Effect.ChooseCardName _ -> memory.with(Memory.CHOSEN_CARD_NAME, Optional.of(asker.name(player)));
            case Effect.ChooseStepOrPhase choice ->
                memory.with(
                        Memory.CHOSEN_STEP_OR_PHASE,
                        Optional.of(asker.chooseOne(player, Question.STEP_OR_PHASE, choice.options())));
        };
    }

    @Rule("608.2c")
    private static void remember(Memory.Key<List<ObjectId>> key, List<ObjectView> cards, Resolution resolution) {
        resolution.remember(
                resolution.memory().with(key, cards.stream().map(ObjectView::id).toList()));
    }

    @Provides
    @Rule("608.2d")
    @IntoMap(value = EffectHandler.class, key = "ChooseOne")
    static EffectHandler chooseOne() {
        return EffectHandler.of(Effect.ChooseOne.class, (effect, resolution) -> {
            var possible = effect.options().stream()
                    .filter(option -> isPossible(option.getFirst(), resolution))
                    .toList();
            for (var player : resolution.players(effect.player())) {
                if (!possible.isEmpty()) {
                    resolution.follow(resolution.resolver().asker().chooseOne(player, Question.OPTION, possible));
                }
            }
        });
    }

    /**
     * A player can't choose something impossible, such as tapping what is already tapped, or removing a counter from
     * what has none. A counter can be put on any object that is still there.
     */
    @Rule({"608.2d", "122.1", "122.6", "701.26a", "701.26b"})
    private static boolean isPossible(Effect effect, Resolution resolution) {
        return switch (effect) {
            case Effect.Tap tap -> resolution.objects(tap.objects()).stream().anyMatch(object -> !isTapped(object));
            case Effect.Untap untap ->
                resolution.objects(untap.objects()).stream().anyMatch(EffectHandlers::isTapped);
            case Effect.PutCounters put -> !resolution.objects(put.objects()).isEmpty();
            case Effect.RemoveCounters remove ->
                resolution.objects(remove.objects()).stream()
                        .anyMatch(object -> Queries.counters(remove.kind(), object) > 0);
            // A continuous effect can always begin, and a value can always be chosen.
            case Effect.Apply _, Effect.ChooseValue _ -> true;
            default -> throw new UnsupportedElementException(effect);
        };
    }

    private static boolean isTapped(ObjectView object) {
        return object.object().status().tapped();
    }

    @Rule("101.2")
    private static boolean canBeCountered(ObjectView spell, Resolution resolution) {
        var table = resolution.resolver().table();
        return spell.object().nature() instanceof Nature.StackAbility
                || !table.rules()
                        .apply(
                                table.current(),
                                spell,
                                rule -> rule instanceof Continuous.CantBeCountered(var spells)
                                        ? Optional.of(spells)
                                        : Optional.empty());
    }

    @Rule({"110.2a", "110.5b", "400.3"})
    private static List<Action.Move> moves(Effect.Move effect, Resolution resolution) {
        if (effect.destination() instanceof Destination.Battlefield battlefield) {
            return entering(effect.objects(), battlefield, resolution);
        }
        var objects = resolution.objects(effect.objects());
        return switch (effect.destination()) {
            case PlayerZone.Hand _ -> toOwners(objects, Zone.HAND);
            case PlayerZone.Graveyard _ -> toOwners(objects, Zone.GRAVEYARD);
            case Destination.OnTop top -> toLibraries(objects, top.order(), resolution, List::reversed, Entry::onTop);
            case Destination.OnBottom bottom ->
                toLibraries(objects, bottom.order(), resolution, UnaryOperator.identity(), UnaryOperator.identity());
            case Destination.Battlefield battlefield -> throw new UnsupportedElementException(battlefield);
        };
    }

    /** The player who puts an object onto the battlefield is the one who chose it, or else the controller. */
    @Rule({"110.2a", "110.5b", "608.2d"})
    private static List<Action.Move> entering(
            Selection.OfObjects objects, Destination.Battlefield battlefield, Resolution resolution) {
        BiPredicate<PlayerId, ObjectView> canEnter =
                (player, object) -> resolution.resolver().announcer().canEnter(object, player);
        var moves = new ArrayList<Action.Move>();
        if (objects instanceof Selection.Chosen chosen) {
            var before = resolution.memory();
            for (var chooser : resolution.players(chosen.chooser())) {
                resolution.remember(before.with(Memory.CURRENT, List.of(chooser)));
                var own = new Selection.Chosen(new Selection.CurrentPlayer(), chosen.quantity(), chosen.objects());
                resolution
                        .objects(own, canEnter)
                        .forEach(object -> moves.add(enter(object, chooser, battlefield, resolution)));
            }
            resolution.remember(resolution.memory().with(Memory.CURRENT, before.get(Memory.CURRENT)));
        } else {
            var you = acting(resolution);
            resolution
                    .objects(objects, canEnter)
                    .forEach(object -> moves.add(enter(object, you, battlefield, resolution)));
        }
        return moves;
    }

    /** Returns the player who follows the instruction: the one who "may" do it, or else the controller. */
    @Rule({"109.5", "110.2a"})
    private static PlayerId acting(Resolution resolution) {
        var current = resolution.memory().get(Memory.CURRENT).stream()
                .flatMap(subject -> subject instanceof PlayerId player ? Stream.of(player) : Stream.empty())
                .toList();
        return current.size() == 1 ? current.getFirst() : resolution.frame().you();
    }

    private static Action.Move enter(
            ObjectView object, PlayerId putBy, Destination.Battlefield battlefield, Resolution resolution) {
        var entry = Entry.under(battlefield.entering().stream()
                .flatMap(how -> how instanceof Entering.UnderControlOf under ? Stream.of(under) : Stream.empty())
                .findFirst()
                .map(under -> controller(object, under, resolution))
                .orElse(putBy));
        var tapped = battlefield.entering().contains(new Entering.Tapped());
        return new Action.Move(object.id(), Zone.BATTLEFIELD, tapped ? entry.asTapped() : entry);
    }

    /** Whichever player the effect names, each object goes to the zone of its owner. */
    @Rule("400.3")
    private static List<Action.Move> toOwners(List<ObjectView> objects, Zone zone) {
        return objects.stream()
                .map(object -> new Action.Move(
                        object.id(), zone, Entry.under(object.object().owner())))
                .toList();
    }

    /** A card in exile remembers who exiled it, and that it is face down if the card says so. */
    @Rule({"406.2", "406.3", "607.2b", "701.13a"})
    static List<Action.Move> toExile(List<ObjectView> objects, List<Exiling> exiling, Function<ObjectId, PlayerId> by) {
        return objects.stream()
                .map(object -> toExile(object.id(), object.object().owner(), exiling, by.apply(object.id())))
                .toList();
    }

    /** Returns the exiling of one object of an owner by a player. */
    @Rule({"400.3", "406.2", "406.3", "701.13a"})
    static Action.Move toExile(ObjectId object, PlayerId owner, List<Exiling> exiling, PlayerId by) {
        return new Action.Move(
                object,
                Zone.EXILE,
                Entry.under(owner)
                        .announced(Announcement.NONE.with(Memory.NONE
                                .with(Memory.EXILED_BY, Optional.of(by))
                                .with(Memory.FACE_DOWN, exiling.contains(new Exiling.FaceDown())))));
    }

    /** Several objects can each enter under the control of their own owner. */
    @Rule("110.2a")
    private static PlayerId controller(ObjectView object, Entering.UnderControlOf under, Resolution resolution) {
        var context = resolution.context();
        // The current object is the one that enters, but the current player is still the one who acts.
        var frame =
                under.player() instanceof Selection.OwnerOf ? context.frame().about(object.id()) : context.frame();
        var players =
                context.queries().players(under.player(), context.queries().context(context.board(), frame));
        if (players.size() != 1) {
            throw new UnsupportedElementException(under);
        }
        return players.iterator().next();
    }

    /**
     * The owner of several cards arranges them, unless their order is random. The first one ends up on top, or above
     * the others at the bottom.
     */
    @Rule("401.4")
    private static List<Action.Move> toLibraries(
            List<ObjectView> objects,
            LibraryOrder order,
            Resolution resolution,
            UnaryOperator<List<ObjectView>> sequence,
            UnaryOperator<Entry> position) {
        var moves = new ArrayList<Action.Move>();
        for (var owner : resolution.state().playersFromActive()) {
            var own = objects.stream()
                    .filter(object -> object.object().owner().equals(owner))
                    .toList();
            var ordered = switch (order) {
                case ANY -> resolution.resolver().asker().order(owner, Question.OBJECT_ORDER, own);
                case RANDOM -> atRandom(resolution, own.size(), own);
            };
            var entry = position.apply(Entry.under(owner));
            sequence.apply(ordered).forEach(object -> moves.add(new Action.Move(object.id(), Zone.LIBRARY, entry)));
        }
        return moves;
    }

    static Action toGraveyard(ObjectView object) {
        return new Action.Move(
                object.id(), Zone.GRAVEYARD, Entry.under(object.object().owner()));
    }

    /** Lets a player choose as many objects as the effect says, or as there are. */
    @Rule("609.3")
    private static List<ObjectView> choose(
            Resolution resolution, PlayerId player, Question question, Quantity quantity, List<ObjectView> among) {
        var context = resolution.context();
        var minimum = Math.min(among.size(), Quantities.minimum(quantity, context));
        var maximum = Math.min(among.size(), Quantities.maximum(quantity, context));
        return resolution.resolver().asker().choose(player, question, minimum, maximum, among);
    }

    private static List<ObjectView> atRandom(Resolution resolution, int amount, List<ObjectView> among) {
        var left = new ArrayList<>(among);
        var chosen = new ArrayList<ObjectView>();
        while (chosen.size() < amount && !left.isEmpty()) {
            chosen.add(left.remove(resolution.state().random(left.size())));
        }
        return chosen;
    }

    /** Starts an effect on the objects that it affects now. */
    @Rule({"611.2c", "611.2d"})
    private static void start(Continuous.Modify modify, Lifetime lifetime, Resolution resolution) {
        var objects = resolution.objects(modify.objects()).stream()
                .map(ObjectView::id)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (!objects.isEmpty()) {
            chooseWords(modify, resolution);
            var timestamp = resolution.state().nextTimestamp();
            var changes =
                    resolution.resolver().layers().resolve(modify.modifications(), resolution.context(), timestamp);
            resolution.state().start(new ResolvedEffect(timestamp, objects, changes, lifetime));
        }
    }

    private static void start(Continuous effect, int remaining, Lifetime lifetime, Resolution resolution) {
        if (remaining > 0) {
            var timestamp = resolution.state().nextTimestamp();
            var frame = lifetime.frame();
            var attachedTo = resolution
                    .context()
                    .board()
                    .known(resolution.frame().source())
                    .object()
                    .status()
                    .attachedTo();
            var memory = frame.memory().with(Memory.ATTACHED, attachedTo);
            resolution.state().start(new ResolvedRule(timestamp, frame.with(memory), effect, remaining, lifetime));
        }
    }

    /** Returns how much damage a shield prevents, or how often another effect applies. */
    @Rule({"614.3", "615.7"})
    private static int remaining(Continuous.Prevent prevention, Resolution resolution) {
        return prevention.amount() instanceof Prevented.Total(var amount)
                ? resolution.count(amount)
                : remaining(prevention.uses());
    }

    private static int remaining(Uses uses) {
        return uses == Uses.ONCE ? 1 : ResolvedRule.UNLIMITED;
    }

    /**
     * All the coins of the effect are flipped before a player chooses which ones to ignore. Coins that are flipped
     * instead of another coin are the result of that flip, which the effect that flips it announces.
     */
    @Provides
    @Rule({"705.1", "705.2", "705.3"})
    @IntoMap(value = EffectHandler.class, key = "FlipCoins")
    static EffectHandler flipCoins() {
        return EffectHandler.of(Effect.FlipCoins.class, (effect, resolution) -> {
            var coins = resolution.resolver().performer().coins();
            var called = resolution.callsFlips();
            var amount = resolution.count(effect.amount());
            var before = coins.count();
            resolution.perform(resolution.players(effect.players()).stream()
                    .flatMap(player -> Stream.generate(() -> new Action.Flip(player, called))
                            .limit(amount))
                    .toList());
            var tossed = coins.takeAfter(before);
            if (resolution.memory().get(Memory.REPLACED_FLIP).isPresent()) {
                resolution.remember(resolution.memory().with(Memory.TOSSED, tossed));
                return;
            }
            var results = coins.results(tossed);
            var flips = Stream.concat(resolution.memory().get(Memory.FLIPS).stream(), results.stream())
                    .toList();
            resolution.remember(resolution.memory().with(Memory.COINS, results).with(Memory.FLIPS, flips));
            resolution
                    .resolver()
                    .performer()
                    .announce(results.stream()
                            .<GameEvent>map(coin -> new GameEvent.CoinFlip(coin.player(), coin.side(), coin.won()))
                            .toList());
        });
    }

    /**
     * Coins are only ignored among those that are flipped instead of another coin. The player chooses which ones once
     * every coin of the effect that flipped that coin has its result.
     */
    @Provides
    @Rule({"614.6", "705.3"})
    @IntoMap(value = EffectHandler.class, key = "IgnoreCoins")
    static EffectHandler ignoreCoins() {
        return EffectHandler.of(Effect.IgnoreCoins.class, (effect, resolution) -> {
            if (resolution.memory().get(Memory.REPLACED_FLIP).isEmpty()) {
                throw new UnsupportedElementException(effect);
            }
            var amount = resolution.count(effect.amount());
            for (var player : resolution.players(effect.player())) {
                var tossed = resolution.memory().get(Memory.TOSSED);
                var own = tossed.stream().filter(toss -> isOf(toss, player)).toList();
                var left = Stream.concat(
                                tossed.stream().filter(toss -> !isOf(toss, player)),
                                Stream.of(new Toss.Ignoring(player, own, amount)))
                        .toList();
                resolution.remember(resolution.memory().with(Memory.TOSSED, left));
            }
        });
    }

    private static boolean isOf(Toss toss, PlayerId player) {
        return switch (toss) {
            case Toss.One one -> one.coin().player().equals(player);
            case Toss.Ignoring ignoring -> ignoring.player().equals(player);
        };
    }

    /**
     * Each player says whether the condition is true, without being shown anything. The guess is right if that is what
     * the condition is at that moment.
     */
    @Provides
    @Rule({"101.4", "608.2d"})
    @IntoMap(value = EffectHandler.class, key = "Guess")
    static EffectHandler guess() {
        return EffectHandler.of(Effect.Guess.class, (effect, resolution) -> {
            var context = resolution.context();
            var truth = context.queries().holds(effect.whether(), context);
            var guesses = new LinkedHashMap<PlayerId, Boolean>();
            for (var player : resolution.players(effect.players())) {
                guesses.put(player, resolution.resolver().asker().confirm(player, Question.GUESS) == truth);
            }
            resolution.remember(resolution.memory().with(Memory.GUESSES, guesses));
        });
    }

    /** The turns are added one at a time in turn order, so that the last of these players takes the first of them. */
    @Provides
    @Rule({"101.4", "500.7"})
    @IntoMap(value = EffectHandler.class, key = "TakeExtraTurn")
    static EffectHandler takeExtraTurn() {
        return EffectHandler.of(Effect.TakeExtraTurn.class, (effect, resolution) -> {
            Consumer<PlayerId> add = switch (effect.after()) {
                case TurnReference.ThisTurn _ -> resolution.state()::addExtraTurn;
                case TurnReference.NextTurnOf _ ->
                    throw new UnsupportedElementException("an extra turn after " + effect.after());
            };
            resolution.players(effect.players()).forEach(add);
        });
    }

    /**
     * The effect waits for the next turn that each of the players takes, and replaces the one that waited for it. The
     * controller is one player, and the turn is the next one of the players who are controlled: the rules know no
     * control of a player during the turn of another.
     */
    @Provides
    @Rule({"724.1", "724.1a", "724.1b", "724.9"})
    @IntoMap(value = EffectHandler.class, key = "ControlPlayer")
    static EffectHandler controlPlayer() {
        return EffectHandler.of(Effect.ControlPlayer.class, (effect, resolution) -> {
            var controllers = resolution.players(effect.controller());
            if (controllers.size() > 1) {
                throw new UnsupportedElementException("several players who control one player: " + controllers);
            }
            if (!(effect.during() instanceof TurnReference.NextTurnOf(var whose))
                    || !Set.copyOf(resolution.players(whose))
                            .equals(Set.copyOf(resolution.players(effect.players())))) {
                throw new UnsupportedElementException("control of a player during " + effect.during());
            }
            for (var controller : controllers) {
                resolution
                        .players(effect.players())
                        .forEach(controlled -> resolution.state().controlDuringNextTurn(controller, controlled));
            }
        });
    }

    @Provides
    @Rule({"101.3", "608.2c"})
    @IntoMap(value = EffectHandler.class, key = "HasNoEffect")
    static EffectHandler hasNoEffect() {
        return EffectHandler.of(Effect.HasNoEffect.class, (effect, resolution) -> resolution.stop());
    }

    /** Stops as soon as nothing can happen any more, because the rest of the process is impossible. */
    @Provides
    @Rule({"101.3", "608.2c"})
    @IntoMap(value = EffectHandler.class, key = "Repeat")
    static EffectHandler repeat() {
        return EffectHandler.of(Effect.Repeat.class, (effect, resolution) -> {
            long before;
            do {
                before = resolution.state().version();
                resolution.follow(effect.effects());
            } while (resolution.state().version() != before && !holds(effect.until(), resolution));
        });
    }

    @Provides
    @Rule({"101.4", "608.2f"})
    @IntoMap(value = EffectHandler.class, key = "EachInTurn")
    static EffectHandler eachInTurn() {
        return EffectHandler.of(Effect.EachInTurn.class, (effect, resolution) -> {
            var first = resolution.players(effect.first()).getFirst();
            for (var player : resolution.state().playersFrom(first)) {
                resolution.remember(resolution.memory().with(Memory.CURRENT, List.of(player)));
                resolution.follow(effect.effects());
            }
        });
    }

    /** The controller of the effect chooses the word to replace, and another of the same kind, as the effect starts. */
    @Rule({"608.2d", "612.2"})
    private static void chooseWords(Continuous.Modify modify, Resolution resolution) {
        var asker = resolution.resolver().asker();
        var player = resolution.frame().you();
        for (var modification : modify.modifications()) {
            if (modification instanceof Modification.ReplaceWord replace) {
                var words = replace.kinds().stream()
                        .sorted()
                        .flatMap(kind -> words(kind).stream())
                        .toList();
                var from = asker.chooseOne(player, Question.WORD, words);
                var others = replace.kinds().stream()
                        .map(EffectHandlers::words)
                        .filter(kind -> kind.contains(from))
                        .flatMap(List::stream)
                        .filter(word -> !word.equals(from))
                        .toList();
                var to = asker.chooseOne(player, Question.WORD, others);
                resolution.remember(resolution.memory().with(Memory.WORDS, List.of(from, to)));
            }
        }
    }

    @Rule({"105.1", "305.6"})
    private static List<Object> words(WordKind kind) {
        return switch (kind) {
            case COLOR -> List.of((Object[]) Color.values());
            case BASIC_LAND_TYPE ->
                List.of(LandType.PLAINS, LandType.ISLAND, LandType.SWAMP, LandType.MOUNTAIN, LandType.FOREST);
        };
    }
}
