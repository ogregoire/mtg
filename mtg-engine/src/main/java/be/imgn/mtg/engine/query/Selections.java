package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Coin;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What each selection refers to. */
final class Selections {
    private Selections() {}

    @Provides
    @Rule("115.1")
    @IntoMap(value = SelectionHandler.class, key = "Subject")
    static SelectionHandler target() {
        return SelectionHandler.of(
                Selection.Subject.class, (selection, context) -> subject(selection.index(), context));
    }

    @Rule("608.2f")
    private static List<Subject> current(Selection selection, Class<? extends Subject> kind, Context context) {
        var current = context.frame().memory().get(Memory.CURRENT).stream()
                .filter(kind::isInstance)
                .toList();
        if (current.isEmpty()) {
            throw new UnsupportedElementException(selection);
        }
        return current;
    }

    /** A target is what was chosen for it. Anything else is what it was when the instructions first used it. */
    @Rule({"115.1", "608.2c"})
    private static List<Subject> subject(int index, Context context) {
        var frame = context.frame();
        var mentions = frame.memory().get(Memory.MENTIONS);
        if (mentions.isEmpty()) {
            return frame.targets().get(index);
        }
        if (index >= mentions.size()) {
            throw new UnsupportedElementException(new Selection.Subject(index));
        }
        if (mentions.get(index) instanceof Selection selection) {
            var fixed = frame.memory().get(Memory.FIXED).get(index);
            return fixed != null
                    ? fixed
                    : context.choices().fix(index, () -> context.queries().subjects(selection, context));
        }
        var before = mentions.subList(0, index).stream()
                .filter(Target.class::isInstance)
                .count();
        return frame.targets().get((int) before);
    }

    @Provides
    @Rule("608.2k")
    @IntoMap(value = SelectionHandler.class, key = "FromEvent")
    static SelectionHandler fromEvent() {
        return SelectionHandler.of(Selection.FromEvent.class, (selection, context) -> switch (selection.role()) {
            case OBJECT ->
                List.of(
                        context.event() instanceof GameEvent.Block block
                                ? sideOfAbility(block, context)
                                : object(context.event()));
            case PLAYER -> List.of(player(context.event()));
            case SOURCE -> List.of(source(context.event()));
            case OTHER_CREATURE -> List.of(otherCreature(context));
            case SPELL_OR_ABILITY -> List.of(spellOrAbility(context.event()));
        });
    }

    @Provides
    @Rule("201.5")
    @IntoMap(value = SelectionHandler.class, key = "This")
    static SelectionHandler thisObject() {
        return SelectionHandler.of(
                Selection.This.class,
                (selection, context) -> List.of(context.frame().source()));
    }

    @Provides
    @Rule({"303.4b", "303.4m"})
    @IntoMap(value = SelectionHandler.class, key = "Enchanted")
    static SelectionHandler enchanted() {
        return SelectionHandler.of(
                Selection.Enchanted.class,
                (selection, context) ->
                        context.frame().memory().get(Memory.ATTACHED).or(() -> attachedTo(context)).stream()
                                .toList());
    }

    /** Whatever the permanent with the ability is attached to, even if it is not an Equipment. */
    @Provides
    @Rule({"301.5a", "301.5f"})
    @IntoMap(value = SelectionHandler.class, key = "Equipped")
    static SelectionHandler equipped() {
        return SelectionHandler.of(
                Selection.Equipped.class,
                (selection, context) ->
                        context.frame().memory().get(Memory.ATTACHED).or(() -> attachedTo(context)).stream()
                                .toList());
    }

    private static Optional<Subject> attachedTo(Context context) {
        return context.board().known(context.frame().source()).object().status().attachedTo();
    }

    @Provides
    @Rule("109.2")
    @IntoMap(value = SelectionHandler.class, key = "Every")
    static SelectionHandler every() {
        return SelectionHandler.of(
                Selection.Every.class,
                (selection, context) -> ids(context.queries().all(selection.objects(), context)));
    }

    @Provides
    @Rule({"608.2d", "107.1c"})
    @IntoMap(value = SelectionHandler.class, key = "Chosen")
    static SelectionHandler chosen() {
        return SelectionHandler.of(Selection.Chosen.class, (selection, context) -> {
            var choosers = context.queries().players(selection.chooser(), context);
            return context.board().state().playersFromActive().stream()
                    .filter(choosers::contains)
                    .flatMap(chooser -> chosen(selection, chooser, context.about(chooser)).stream())
                    .toList();
        });
    }

    private static List<Subject> chosen(Selection.Chosen selection, PlayerId chooser, Context context) {
        var among = context.queries().members(selection.objects(), context).stream()
                .filter(object -> context.choices().isPossible(chooser, object))
                .toList();
        var minimum = switch (selection.quantity()) {
            case Amount amount -> Math.min(among.size(), context.queries().count(amount, context));
            case Quantity.UpTo _, Quantity.AnyNumber _ -> 0;
            case Quantity.OneOf _ -> throw new UnsupportedElementException(selection);
        };
        var maximum = switch (selection.quantity()) {
            case Amount _ -> minimum;
            case Quantity.UpTo upTo -> Math.min(among.size(), context.queries().count(upTo.amount(), context));
            case Quantity.AnyNumber _ -> among.size();
            case Quantity.OneOf _ -> throw new UnsupportedElementException(selection);
        };
        return ids(context.choices().choose(chooser, minimum, maximum, among));
    }

    @Provides
    @Rule("109.5")
    @IntoMap(value = SelectionHandler.class, key = "You")
    static SelectionHandler you() {
        return SelectionHandler.of(
                Selection.You.class,
                (selection, context) -> List.of(context.frame().you()));
    }

    @Provides
    @Rule({"102.1", "102.2"})
    @IntoMap(value = SelectionHandler.class, key = "EachPlayer")
    static SelectionHandler eachPlayer() {
        return SelectionHandler.of(
                Selection.EachPlayer.class,
                (selection, context) -> context.board().state().players().stream()
                        .filter(player -> switch (selection.group()) {
                            case ALL -> true;
                            case OPPONENTS -> !player.equals(context.frame().you());
                        })
                        .map(Subject.class::cast)
                        .toList());
    }

    /** Without teams, the opponents of a player are all the other players. */
    @Provides
    @Rule({"102.2", "102.3"})
    @IntoMap(value = SelectionHandler.class, key = "OpponentsOf")
    static SelectionHandler opponentsOf() {
        return SelectionHandler.of(Selection.OpponentsOf.class, (selection, context) -> {
            var players = context.queries().players(selection.players(), context);
            return context.board().state().players().stream()
                    .filter(opponent -> players.stream().anyMatch(player -> !player.equals(opponent)))
                    .<Subject>map(opponent -> opponent)
                    .toList();
        });
    }

    @Provides
    @Rule({"109.4", "108.4a"})
    @IntoMap(value = SelectionHandler.class, key = "ControllerOf")
    static SelectionHandler controllerOf() {
        return SelectionHandler.of(
                Selection.ControllerOf.class,
                (selection, context) -> context.queries().objects(selection.objects(), context).stream()
                        .map(ObjectView::controller)
                        .distinct()
                        .map(Subject.class::cast)
                        .toList());
    }

    @Provides
    @Rule("108.3")
    @IntoMap(value = SelectionHandler.class, key = "OwnerOf")
    static SelectionHandler ownerOf() {
        return SelectionHandler.of(
                Selection.OwnerOf.class,
                (selection, context) -> context.queries().objects(selection.objects(), context).stream()
                        .map(object -> object.object().owner())
                        .distinct()
                        .map(Subject.class::cast)
                        .toList());
    }

    @Provides
    @Rule("102.1")
    @IntoMap(value = SelectionHandler.class, key = "ActivePlayer")
    static SelectionHandler activePlayer() {
        return SelectionHandler.of(
                Selection.ActivePlayer.class,
                (selection, context) -> List.of(context.board().state().turn().activePlayer()));
    }

    @Provides
    @Rule("701.23a")
    @IntoMap(value = SelectionHandler.class, key = "Found")
    static SelectionHandler found() {
        return remembered(Selection.Found.class, Memory.FOUND);
    }

    @Provides
    @Rule("701.20a")
    @IntoMap(value = SelectionHandler.class, key = "Revealed")
    static SelectionHandler revealed() {
        return remembered(Selection.Revealed.class, Memory.REVEALED);
    }

    @Provides
    @Rule({"608.2c", "701.20a"})
    @IntoMap(value = SelectionHandler.class, key = "LastRevealed")
    static SelectionHandler lastRevealed() {
        return remembered(Selection.LastRevealed.class, Memory.LAST_REVEALED);
    }

    @Provides
    @Rule("701.20e")
    @IntoMap(value = SelectionHandler.class, key = "LookedAt")
    static SelectionHandler lookedAt() {
        return remembered(Selection.LookedAt.class, Memory.LOOKED_AT);
    }

    @Provides
    @Rule({"111.1", "608.2c"})
    @IntoMap(value = SelectionHandler.class, key = "Created")
    static SelectionHandler created() {
        return remembered(Selection.Created.class, Memory.CREATED);
    }

    @Provides
    @Rule("608.2d")
    @IntoMap(value = SelectionHandler.class, key = "ChosenCards")
    static SelectionHandler chosenCards() {
        return remembered(Selection.ChosenCards.class, Memory.CHOSEN_CARDS);
    }

    @Rule("608.2c")
    private static SelectionHandler remembered(Class<? extends Selection> type, Memory.Key<List<ObjectId>> cards) {
        return SelectionHandler.of(
                type,
                (selection, context) -> List.copyOf(context.frame().memory().get(cards)));
    }

    /**
     * The creature on the other side of a block. The side of the ability is its source, or the creature that its source
     * is attached to.
     */
    @Rule({"301.5a", "509.3b", "509.3d"})
    private static Subject otherCreature(Context context) {
        if (!(context.event() instanceof GameEvent.Block block)) {
            throw new UnsupportedElementException(context.event());
        }
        var known = context.frame().memory().get(Memory.OTHER_CREATURE);
        if (known.isPresent()) {
            return known.get();
        }
        var source = context.frame().source();
        var attached = context.frame().memory().get(Memory.ATTACHED).or(() -> attachedTo(context));
        var blocker = block.blocker().id();
        var attacker = block.attacker().id();
        if (blocker.equals(source) || attached.filter(blocker::equals).isPresent()) {
            return attacker;
        }
        if (attacker.equals(source) || attached.filter(attacker::equals).isPresent()) {
            return blocker;
        }
        throw new UnsupportedElementException(context.event());
    }

    /**
     * The creature of a block that the ability is about: the one on the other side than the creature that the ability
     * knew as the other one when it triggered. Without that, it is the blocking creature.
     */
    @Rule({"509.3b", "509.3d", "603.2", "608.2h"})
    private static Subject sideOfAbility(GameEvent.Block block, Context context) {
        var other = context.frame().memory().get(Memory.OTHER_CREATURE);
        return other.filter(block.blocker().id()::equals).isPresent()
                ? block.attacker().id()
                : block.blocker().id();
    }

    private static List<Subject> ids(List<ObjectView> objects) {
        return objects.stream().map(ObjectView::id).map(Subject.class::cast).toList();
    }

    @Rule("603.2")
    private static Subject object(GameEvent event) {
        if (event.subject() instanceof ObjectId object) {
            return object;
        }
        throw new UnsupportedElementException(event);
    }

    @Rule({"603.2", "601.2a", "701.9a", "400.3"})
    private static Subject player(GameEvent event) {
        if (event instanceof GameEvent.SpellCast cast) {
            return cast.spell().controller();
        }
        if (event instanceof GameEvent.Discard discard) {
            return discard.card().object().owner();
        }
        if (event instanceof GameEvent.ZoneChange change
                && change.after()
                        .filter(card -> card.object().zone() == Zone.HAND)
                        .isPresent()) {
            return change.after().orElseThrow().object().owner();
        }
        if (event.subject() instanceof PlayerId player) {
            return player;
        }
        throw new UnsupportedElementException(event);
    }

    @Rule({"115.1", "603.2"})
    private static Subject spellOrAbility(GameEvent event) {
        if (event instanceof GameEvent.BecameTarget became) {
            return became.by().id();
        }
        throw new UnsupportedElementException(event);
    }

    @Rule({"603.2", "120.1"})
    private static Subject source(GameEvent event) {
        return switch (event) {
            case GameEvent.DamageToPermanent damage -> damage.source().id();
            case GameEvent.DamageToPlayer damage -> damage.source().id();
            default -> throw new UnsupportedElementException(event);
        };
    }

    @Provides
    @Rule({"401.1", "108.2b"})
    @IntoMap(value = SelectionHandler.class, key = "Top")
    static SelectionHandler top() {
        return SelectionHandler.of(Selection.Top.class, (selection, context) -> {
            var amount = Math.max(0, context.queries().count(selection.amount(), context));
            return context.queries().players(selection.zone().player(), context).stream()
                    .flatMap(player -> cards(player, context).stream().limit(amount))
                    .map(Subject.class::cast)
                    .toList();
        });
    }

    /**
     * Returns the cards of a library from the top. A token or a copy of a card that lies there until it ceases to exist
     * is not one.
     */
    @Rule({"108.2", "108.2b", "111.7"})
    private static List<ObjectId> cards(PlayerId owner, Context context) {
        return context.board().state().zone(Zone.LIBRARY, owner).stream()
                .filter(object -> !context.board().known(object).object().isCeasingToExist())
                .toList();
    }

    /** The cards from the top down to the first one of the kind, or the whole library if it has none. */
    @Provides
    @Rule({"401.1", "608.2c", "108.2b"})
    @IntoMap(value = SelectionHandler.class, key = "TopUntil")
    static SelectionHandler topUntil() {
        return SelectionHandler.of(
                Selection.TopUntil.class,
                (selection, context) -> context
                        .queries()
                        .players(selection.zone().player(), context)
                        .stream()
                        .flatMap(player -> topUntil(selection.card(), player, context).stream())
                        .toList());
    }

    private static List<Subject> topUntil(ObjectFilter card, PlayerId player, Context context) {
        var cards = new ArrayList<Subject>();
        for (var next : cards(player, context)) {
            cards.add(next);
            if (context.queries().matches(card, context.board().known(next), context)) {
                break;
            }
        }
        return cards;
    }

    @Provides
    @Rule("608.2k")
    @IntoMap(value = SelectionHandler.class, key = "Sacrificed")
    static SelectionHandler sacrificed() {
        return SelectionHandler.of(
                Selection.Sacrificed.class,
                (selection, context) -> List.copyOf(context.frame().memory().get(Memory.SACRIFICED)));
    }

    @Provides
    @Rule({"609.7a", "609.7b"})
    @IntoMap(value = SelectionHandler.class, key = "ChosenSource")
    static SelectionHandler chosenSource() {
        return SelectionHandler.of(Selection.ChosenSource.class, (selection, context) -> {
            var memory = context.frame().memory();
            var kind = memory.get(Memory.KIND_OF_SOURCE).orElseGet(ObjectFilter.Any::new);
            return memory.get(Memory.SOURCES).stream()
                    .filter(source ->
                            context.queries().matches(kind, context.board().known(source), context))
                    .<Subject>map(source -> source)
                    .toList();
        });
    }

    /** After combat, this is the player that it attacked last. */
    @Provides
    @Rule("508.5")
    @IntoMap(value = SelectionHandler.class, key = "DefendingPlayer")
    static SelectionHandler defendingPlayer() {
        return SelectionHandler.of(Selection.DefendingPlayer.class, (selection, context) -> {
            var creature = context.board().known(context.frame().source());
            if (creature.object().status().combat().orElse(null) instanceof CombatRole.Attacking role) {
                return role.attacked().stream().toList();
            }
            return context.board().state().history().reversed().stream()
                    .flatMap(past -> past.event() instanceof GameEvent.Attack(var attacker, var attacked)
                                    && attacker.id().equals(creature.id())
                            ? Stream.of(attacked)
                            : Stream.empty())
                    .limit(1)
                    .toList();
        });
    }

    @Provides
    @Rule("608.2f")
    @IntoMap(value = SelectionHandler.class, key = "It")
    static SelectionHandler it() {
        return SelectionHandler.of(
                Selection.Each.It.class, (selection, context) -> current(selection, ObjectId.class, context));
    }

    /** The group is all its objects; what is said about each one is worked out where the group is used. */
    @Provides
    @Rule({"109.2", "608.2f"})
    @IntoMap(value = SelectionHandler.class, key = "Each")
    static SelectionHandler each() {
        return SelectionHandler.of(
                Selection.Each.class,
                (selection, context) -> ids(context.queries().members(selection.objects(), context)));
    }

    @Provides
    @Rule("608.2f")
    @IntoMap(value = SelectionHandler.class, key = "CurrentPlayer")
    static SelectionHandler currentPlayer() {
        return SelectionHandler.of(
                Selection.CurrentPlayer.class, (selection, context) -> current(selection, PlayerId.class, context));
    }

    /** Only the objects that are in the zone now: one that left it is another object, wherever it last was. */
    @Provides
    @Rule({"109.2a", "400.7"})
    @IntoMap(value = SelectionHandler.class, key = "In")
    static SelectionHandler in() {
        return SelectionHandler.of(
                Selection.In.class,
                (selection, context) -> ids(context.queries().subjects(selection.objects(), context).stream()
                        .flatMap(subject -> subject instanceof ObjectId id
                                ? context.board().current(id).stream()
                                : Stream.<ObjectView>empty())
                        .filter(object -> context.queries().isIn(selection.zone(), object, context))
                        .toList()));
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = SelectionHandler.class, key = "MovedTo")
    static SelectionHandler moved() {
        return SelectionHandler.of(Selection.MovedTo.class, (selection, context) -> putInto(selection.zone(), context));
    }

    /** The cards that this spell or ability exiled, and those that the abilities of its source exiled before. */
    @Provides
    @Rule({"400.7j", "607.1c", "607.2a", "608.2c"})
    @IntoMap(value = SelectionHandler.class, key = "Exiled")
    static SelectionHandler exiled() {
        return SelectionHandler.of(
                Selection.Exiled.class,
                (_, context) -> Stream.concat(
                                context
                                        .board()
                                        .state()
                                        .exiledWith(context.frame().source())
                                        .stream(),
                                putInto(Zone.EXILE, context).stream())
                        .distinct()
                        .toList());
    }

    @Provides
    @Rule({"607.2a", "607.2b"})
    @IntoMap(value = SelectionHandler.class, key = "ExiledWith")
    static SelectionHandler exiledWith() {
        return SelectionHandler.of(
                Selection.ExiledWith.class,
                (selection, context) -> context.queries().subjects(selection.object(), context).stream()
                        .flatMap(source -> source instanceof ObjectId id
                                ? context.board().state().exiledWith(id).stream()
                                : Stream.empty())
                        .<Subject>map(card -> card)
                        .distinct()
                        .toList());
    }

    /** The copies that were made and that still exist. */
    @Provides
    @Rule({"608.2c", "707.12"})
    @IntoMap(value = SelectionHandler.class, key = "TheCopy")
    static SelectionHandler theCopy() {
        return SelectionHandler.of(
                Selection.TheCopy.class,
                (selection, context) -> context.frame().memory().get(Memory.COPIES).stream()
                        .filter(copy -> context.board().current(copy).isPresent())
                        .<Subject>map(copy -> copy)
                        .toList());
    }

    /** The card that became an object in exile after all the others. */
    @Provides
    @Rule({"400.7", "607.2a"})
    @IntoMap(value = SelectionHandler.class, key = "LastExiled")
    static SelectionHandler lastExiled() {
        return SelectionHandler.of(
                Selection.LastExiled.class,
                (selection, context) -> context.queries().all(selection.cards(), context).stream()
                        .filter(card -> card.object().zone() == Zone.EXILE)
                        .max(Comparator.comparingLong(card -> card.object().timestamp()))
                        .<Subject>map(ObjectView::id)
                        .stream()
                        .toList());
    }

    private static List<Subject> putInto(Zone zone, Context context) {
        return context.frame().memory().get(Memory.MOVED).getOrDefault(zone, List.of()).stream()
                .filter(moved -> isStillIn(zone, moved, context))
                .<Subject>map(moved -> moved)
                .toList();
    }

    /** A card in a hidden zone is remembered as the object that it was before, which can't be found any more. */
    @Rule({"400.2", "400.7j"})
    private static boolean isStillIn(Zone zone, ObjectId moved, Context context) {
        return context.board()
                .state()
                .object(moved)
                .map(object -> object.zone() == zone)
                .orElse(zone == Zone.HAND || zone == Zone.LIBRARY);
    }

    @Provides
    @Rule({"101.4", "118.12"})
    @IntoMap(value = SelectionHandler.class, key = "AnyOf")
    static SelectionHandler anyOf() {
        return SelectionHandler.of(
                Selection.AnyOf.class,
                (selection, context) -> context.queries().subjects(selection.players(), context));
    }

    @Provides
    @Rule("608.2")
    @IntoMap(value = SelectionHandler.class, key = "Together")
    static SelectionHandler together() {
        return SelectionHandler.of(
                Selection.Together.class,
                (selection, context) -> selection.selections().stream()
                        .flatMap(group -> context.queries().subjects(group, context).stream())
                        .distinct()
                        .toList());
    }

    @Provides
    @Rule("102.1")
    @IntoMap(value = SelectionHandler.class, key = "Except")
    static SelectionHandler except() {
        return SelectionHandler.of(Selection.Except.class, (selection, context) -> {
            var excluded = context.queries().players(selection.players(), context);
            return context.board().state().players().stream()
                    .filter(player -> !excluded.contains(player))
                    .<Subject>map(player -> player)
                    .toList();
        });
    }

    @Provides
    @Rule("705.2")
    @IntoMap(value = SelectionHandler.class, key = "WhoFlipped")
    static SelectionHandler whoFlipped() {
        return SelectionHandler.of(Selection.WhoFlipped.class, (selection, context) -> {
            return context.frame().memory().get(Memory.COINS).stream()
                    .filter(coin -> coin.side() == selection.side())
                    .<Subject>map(Coin::player)
                    .distinct()
                    .toList();
        });
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = SelectionHandler.class, key = "JustExiled")
    static SelectionHandler justExiled() {
        return SelectionHandler.of(
                Selection.JustExiled.class,
                (_, context) -> context.frame().memory().get(Memory.JUST_EXILED).stream()
                        .filter(card -> isStillIn(Zone.EXILE, card, context))
                        .<Subject>map(card -> card)
                        .toList());
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = SelectionHandler.class, key = "WhoExiled")
    static SelectionHandler whoExiled() {
        return SelectionHandler.of(Selection.WhoExiled.class, (selection, context) -> {
            var exilers = context.frame().memory().get(Memory.EXILERS);
            return context.queries().subjects(selection.cards(), context).stream()
                    .filter(exilers::containsKey)
                    .<Subject>map(exilers::get)
                    .distinct()
                    .toList();
        });
    }

    @Provides
    @Rule("608.2c")
    @IntoMap(value = SelectionHandler.class, key = "TiedPlayers")
    static SelectionHandler tiedPlayers() {
        return SelectionHandler.of(
                Selection.TiedPlayers.class,
                (_, context) -> context.frame().memory().get(Memory.TIED).stream()
                        .<Subject>map(player -> player)
                        .toList());
    }

    /** Several players can have the lowest or the greatest life total: then one player chooses one of them. */
    @Provides
    @Rule({"119.1", "608.2d"})
    @IntoMap(value = SelectionHandler.class, key = "WithLifeTotal")
    static SelectionHandler withLifeTotal() {
        return SelectionHandler.of(Selection.WithLifeTotal.class, (selection, context) -> {
            var state = context.board().state();
            var totals = state.players().stream()
                    .mapToInt(player -> state.player(player).life())
                    .summaryStatistics();
            var wanted = selection.extreme() == Extreme.LOWEST ? totals.getMin() : totals.getMax();
            var tied = state.playersFromActive().stream()
                    .filter(player -> state.player(player).life() == wanted)
                    .toList();
            if (tied.size() == 1) {
                return List.of(tied.getFirst());
            }
            var choosers = context.queries().players(selection.chooserIfTied(), context);
            if (choosers.size() != 1) {
                throw new UnsupportedElementException(selection);
            }
            return List.of(context.choices().choosePlayer(choosers.getFirst(), tied));
        });
    }

    /** The players of the events of the period that match, each once, in turn order. */
    @Provides
    @Rule("608.2i")
    @IntoMap(value = SelectionHandler.class, key = "Who")
    static SelectionHandler who() {
        return SelectionHandler.of(Selection.Who.class, (selection, context) -> {
            var state = context.board().state();
            var players = state.historyOf(selection.period())
                    .filter(event -> context.queries().matches(selection.did(), event, context))
                    .map(Selections::player)
                    .collect(Collectors.toSet());
            return state.playersFromActive().stream()
                    .filter(players::contains)
                    .map(Subject.class::cast)
                    .toList();
        });
    }
}
