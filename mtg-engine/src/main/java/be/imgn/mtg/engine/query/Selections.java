package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;

/** What each selection refers to. */
final class Selections {
    private Selections() {}

    @Provides
    @Rule("115.1")
    @IntoMap(value = SelectionHandler.class, key = "Target")
    static SelectionHandler target() {
        return SelectionHandler.of(
                Selection.Target.class,
                (selection, context) -> context.frame().targets().get(selection.index()));
    }

    @Provides
    @Rule("608.2k")
    @IntoMap(value = SelectionHandler.class, key = "FromEvent")
    static SelectionHandler fromEvent() {
        return SelectionHandler.of(Selection.FromEvent.class, (selection, context) -> switch (selection.role()) {
            case SUBJECT -> List.of(context.event().subject());
            case SOURCE -> List.of(source(context.event()));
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
    @Rule({"303.4b", "301.5a"})
    @IntoMap(value = SelectionHandler.class, key = "Attached")
    static SelectionHandler attached() {
        return SelectionHandler.of(
                Selection.Attached.class,
                (selection, context) ->
                        context.board().known(context.frame().source()).object().status().attachedTo().stream()
                                .toList());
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
            var among = context.queries().all(selection.objects(), context);
            var chooser =
                    context.queries().players(selection.chooser(), context).getFirst();
            var minimum = switch (selection.quantity()) {
                case Quantity.Exactly exactly ->
                    Math.min(among.size(), context.queries().count(exactly.amount(), context));
                case Quantity.UpTo _, Quantity.AnyNumber _ -> 0;
            };
            var maximum = switch (selection.quantity()) {
                case Quantity.Exactly _ -> minimum;
                case Quantity.UpTo upTo ->
                    Math.min(among.size(), context.queries().count(upTo.amount(), context));
                case Quantity.AnyNumber _ -> among.size();
            };
            return ids(context.choices().choose(chooser, minimum, maximum, among));
        });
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
    @IntoMap(value = SelectionHandler.class, key = "Each")
    static SelectionHandler each() {
        return SelectionHandler.of(
                Selection.Each.class,
                (selection, context) -> context.board().state().players().stream()
                        .filter(player -> switch (selection.group()) {
                            case ALL -> true;
                            case OPPONENTS, OTHERS ->
                                !player.equals(context.frame().you());
                        })
                        .map(Subject.class::cast)
                        .toList());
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

    private static List<Subject> ids(List<ObjectView> objects) {
        return objects.stream().map(ObjectView::id).map(Subject.class::cast).toList();
    }

    @Rule({"603.2", "120.1"})
    private static Subject source(GameEvent event) {
        return switch (event) {
            case GameEvent.DamageToPermanent damage -> damage.source().id();
            case GameEvent.DamageToPlayer damage -> damage.source().id();
            case GameEvent.SpellCast cast -> cast.spell().controller();
            case GameEvent.Block block -> block.attacker().id();
            default -> throw new UnsupportedElementException(event);
        };
    }
}
