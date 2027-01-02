package be.imgn.mtg.engine.testing;

import be.imgn.mtg.engine.state.CardId;
import be.imgn.mtg.engine.state.Chance;
import be.imgn.mtg.engine.state.Counters;
import be.imgn.mtg.engine.state.GameObject;
import be.imgn.mtg.engine.state.GameState;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Status;
import be.imgn.mtg.engine.state.Turn;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.select.Zone;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Creates the state of a game from what the players have. */
final class Placement {
    private static final int LIBRARY = 20;
    private static final PlayerSetup.Placed FILLER = new PlayerSetup.Placed(Reference.parse("Plains"), false);

    private final GameState state;
    private final Names names = new Names();
    private final Map<ObjectId, Reference> permanents = new LinkedHashMap<>();
    private int cards;

    Placement(Map<Player, PlayerSetup> players, Turn turn, Chance chance) {
        state = new GameState(players.keySet().stream().map(Player::id).toList(), chance);
        state.setTurn(turn);
        players.forEach((player, setup) -> place(player.id(), setup));
        players.values().forEach(this::attach);
        players.values().forEach(this::putCounters);
    }

    GameState state() {
        return state;
    }

    Names names() {
        return names;
    }

    private void place(PlayerId player, PlayerSetup setup) {
        state.updatePlayer(
                player, before -> before.withLife(setup.startingLife()).withMana(setup.startingMana()));
        for (var zone : Zone.values()) {
            var placed = zone == Zone.LIBRARY && !setup.cards().containsKey(zone)
                    ? Collections.nCopies(LIBRARY, FILLER)
                    : setup.cards().getOrDefault(zone, List.of());
            placed.forEach(card -> place(player, card, zone));
        }
    }

    private void place(PlayerId player, PlayerSetup.Placed placed, Zone zone) {
        var id = new CardId(cards++);
        var card = placed.card();
        if (!card.label().isEmpty()) {
            names.label(id, card.label());
        }
        var object = state.create(new Nature.Card(id, Cards.card(card.name())), player, player, zone);
        if (object.isPermanent()) {
            state.update(object.withStatus(Status.INITIAL.withTapped(placed.tapped())));
            state.beganTurnWith(List.of(object.id()));
            permanents.put(object.id(), card);
        }
    }

    private void attach(PlayerSetup setup) {
        setup.attachments().forEach((attachment, permanent) -> {
            var object = find(attachment);
            state.update(object.withStatus(
                    object.status().withAttachedTo(Optional.of(find(permanent).id()))));
        });
    }

    private void putCounters(PlayerSetup setup) {
        setup.startingCounters().forEach((permanent, kinds) -> {
            var counters = new LinkedHashMap<CounterKind, Counters>();
            kinds.forEach((kind, count) -> counters.put(kind, new Counters(count, state.nextTimestamp())));
            state.update(find(permanent).withCounters(counters));
        });
    }

    private GameObject find(Reference reference) {
        var found = permanents.keySet().stream()
                .filter(id -> reference.isPartOf(permanents.getOrDefault(id, reference)))
                .toList();
        if (found.size() != 1) {
            throw new AssertionError("%s means %d of the permanents".formatted(reference, found.size()));
        }
        return state.object(found.getFirst()).orElseThrow();
    }
}
