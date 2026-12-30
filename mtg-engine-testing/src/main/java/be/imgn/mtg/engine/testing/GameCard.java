package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.CombatRole;
import be.imgn.mtg.engine.state.ObjectView;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** A permanent, spell or ability as it is at some moment, after all continuous effects. */
@Rule("613.1")
public final class GameCard {
    private final ObjectView object;
    private final Board board;
    private final Names names;

    GameCard(ObjectView object, Board board, Names names) {
        this.object = object;
        this.board = board;
        this.names = names;
    }

    Optional<Integer> power() {
        var power = object.characteristics().power();
        return power.isPresent() ? Optional.of(power.getAsInt()) : Optional.empty();
    }

    Optional<Integer> toughness() {
        var toughness = object.characteristics().toughness();
        return toughness.isPresent() ? Optional.of(toughness.getAsInt()) : Optional.empty();
    }

    Set<String> colors() {
        return object.characteristics().colors().stream().map(Labels::word).collect(Collectors.toSet());
    }

    /** Returns all types together, such as "legendary", "creature" and "goblin". */
    Set<String> types() {
        var types = object.characteristics().types();
        return Stream.of(types.supertypes(), types.cardTypes(), types.subtypes())
                .flatMap(Set::stream)
                .map(type -> Labels.word((Enum<?>) type))
                .collect(Collectors.toSet());
    }

    List<String> keywords() {
        return Abilities.keywords(object);
    }

    int abilities() {
        return object.characteristics().abilities().size();
    }

    boolean isTapped() {
        return object.object().status().tapped();
    }

    int damage() {
        return object.object().status().damage();
    }

    Player controller() {
        return Player.of(object.controller());
    }

    Optional<String> attachedTo() {
        return object.object().status().attachedTo().map(subject -> names.describe(subject, board));
    }

    boolean isAttacking() {
        return object.object().status().combat().orElse(null) instanceof CombatRole.Attacking;
    }

    boolean isBlocking() {
        return object.object().status().combat().orElse(null) instanceof CombatRole.Blocking;
    }

    int counters(String kind) {
        var counters = object.object().counters().get(CounterNames.kind(kind));
        return counters == null ? 0 : counters.count();
    }

    @Override
    public String toString() {
        var text = new StringBuilder(names.describe(object, board));
        power().ifPresent(power ->
                text.append(" %d/%d".formatted(power, toughness().orElse(0))));
        if (isTapped()) {
            text.append(", tapped");
        }
        if (damage() > 0) {
            text.append(", damage ").append(damage());
        }
        if (!keywords().isEmpty()) {
            text.append(", ").append(String.join(", ", keywords()));
        }
        object.object()
                .counters()
                .forEach((kind, counters) ->
                        text.append(", %d %s".formatted(counters.count(), CounterNames.describe(kind))));
        attachedTo().ifPresent(other -> text.append(", attached to ").append(other));
        if (isAttacking()) {
            text.append(", attacking");
        }
        if (isBlocking()) {
            text.append(", blocking");
        }
        return text.toString();
    }
}
