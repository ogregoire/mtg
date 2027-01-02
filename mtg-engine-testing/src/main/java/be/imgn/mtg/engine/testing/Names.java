package be.imgn.mtg.engine.testing;

import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Names everything in the game, and finds it by those names. */
final class Names {
    private final Map<CardId, String> labels = new LinkedHashMap<>();

    void label(CardId card, String label) {
        if (labels.containsValue(label)) {
            throw new AssertionError("Two cards have the label #" + label);
        }
        labels.put(card, label);
    }

    private String label(ObjectView object) {
        return object.object().nature() instanceof Nature.Card card ? labels.getOrDefault(card.id(), "") : "";
    }

    /**
     * Returns the name of an object. An ability on the stack is named after its source, and a card that was exiled face
     * down has the name that is printed on it, which the game does not show.
     */
    String name(ObjectView object, Board board) {
        if (object.object().nature() instanceof Nature.StackAbility ability) {
            return "ability of " + name(board.known(ability.source()), board);
        }
        if (object.object().isFaceDown()
                && object.object().nature() instanceof Nature.Card card
                && card.definition().layout() instanceof Layout.Normal normal) {
            return normal.face().name().name();
        }
        return object.characteristics().names().stream().map(Named::name).collect(Collectors.joining(" and "));
    }

    String describe(ObjectView object, Board board) {
        var label = label(object);
        return name(object, board) + (label.isEmpty() ? "" : "#" + label);
    }

    String describe(Subject subject, Board board) {
        return switch (subject) {
            case PlayerId player -> Player.of(player).toString();
            case ObjectId object -> describe(board.known(object), board);
        };
    }

    boolean matches(Reference reference, ObjectView object, Board board) {
        var hasName = reference.name().isEmpty()
                || reference.name().equals(name(object, board))
                || object.characteristics().names().contains(new Named(reference.name()));
        return hasName && (reference.label().isEmpty() || reference.label().equals(label(object)));
    }

    /**
     * Returns the only object that a reference means. Several objects are as good as one if nothing tells them apart.
     */
    ObjectView find(Reference reference, List<ObjectView> among, String where, Board board) {
        var found = among.stream()
                .filter(object -> matches(reference, object, board))
                .toList();
        if (found.isEmpty()) {
            throw new AssertionError(
                    "There is no %s %s, only %s".formatted(reference, where, describeAll(among, board)));
        }
        checkAlike(reference, found, board);
        return found.getFirst();
    }

    void checkAlike(Reference reference, List<ObjectView> found, Board board) {
        if (found.stream().map(object -> look(object, board)).distinct().count() > 1) {
            throw new AssertionError("%s can mean several different objects. Give one a label, as in \"%s#other\""
                    .formatted(reference, reference));
        }
    }

    List<String> describeAll(List<ObjectView> objects, Board board) {
        return objects.stream().map(object -> describe(object, board)).toList();
    }

    /** Returns everything that tells an object apart from others with the same name. */
    private static List<Object> look(ObjectView object, Board board) {
        var characteristics = object.characteristics();
        var attached = board.objects().stream()
                .filter(other -> other.object().status().attachedTo().equals(Optional.of(object.id())))
                .toList();
        return List.of(
                object.object().owner(),
                object.controller(),
                object.object().zone(),
                object.object().counters().entrySet().stream()
                        .collect(Collectors.toMap(
                                Map.Entry::getKey, entry -> entry.getValue().count())),
                object.object().status(),
                board.state().isSteady(object.id()),
                attached,
                characteristics.withAbilities(List.of()),
                characteristics.abilities().stream().map(HeldAbility::written).toList());
    }
}
