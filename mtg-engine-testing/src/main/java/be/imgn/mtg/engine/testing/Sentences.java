package be.imgn.mtg.engine.testing;

import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.Subject;

/** Describes events. */
final class Sentences {
    private final Names names;
    private final Board board;

    Sentences(Names names, Board board) {
        this.names = names;
        this.board = board;
    }

    private String name(ObjectView object) {
        return names.describe(object, board);
    }

    private String name(Subject subject) {
        return names.describe(subject, board);
    }

    String describe(GameEvent event) {
        return switch (event) {
            case GameEvent.ZoneChange change -> describe(change);
            case GameEvent.DamageToPermanent damage ->
                "%s deals %d damage to %s".formatted(name(damage.source()), damage.amount(), name(damage.permanent()));
            case GameEvent.DamageToPlayer damage ->
                "%s deals %d damage to %s".formatted(name(damage.source()), damage.amount(), name(damage.player()));
            case GameEvent.DamageDealt damage ->
                "%s deals %d damage in all".formatted(name(damage.source()), damage.amount());
            case GameEvent.LifeGain gain -> "%s gains %d life".formatted(name(gain.player()), gain.amount());
            case GameEvent.LifeLoss loss -> "%s loses %d life".formatted(name(loss.player()), loss.amount());
            case GameEvent.Attack attack -> "%s attacks %s".formatted(name(attack.attacker()), name(attack.attacked()));
            case GameEvent.Block block -> "%s blocks %s".formatted(name(block.blocker()), name(block.attacker()));
            case GameEvent.CoinFlip flip -> "%s flips %s".formatted(name(flip.player()), Labels.word(flip.side()));
            case GameEvent.Look look -> "%s looks at %s".formatted(name(look.player()), name(look.card()));
            default -> "%s %s".formatted(name(event.subject()), verb(event));
        };
    }

    private String describe(GameEvent.ZoneChange change) {
        if (change.before().isEmpty()) {
            return "%s is created".formatted(change.after().map(this::name).orElseThrow());
        }
        var before = change.before().get();
        return "%s moves from %s to %s"
                .formatted(
                        name(before),
                        Labels.word(before.object().zone()),
                        change.after()
                                .map(after -> Labels.word(after.object().zone()))
                                .orElse("nowhere"));
    }

    private static String verb(GameEvent event) {
        return switch (event) {
            case GameEvent.TurnPartBegan began -> "begins " + Labels.word(began.part());
            case GameEvent.DamageTaken damage -> "is dealt %d damage in all".formatted(damage.amount());
            case GameEvent.DamageTakenByPlayer damage -> "is dealt %d damage in all".formatted(damage.amount());
            case GameEvent.CardDraw _ -> "draws a card";
            case GameEvent.Shuffle _ -> "shuffles their library";
            default -> undergone(event);
        };
    }

    /** What is done to the subject of an event. */
    private static String undergone(GameEvent event) {
        return switch (event) {
            case GameEvent.SpellCast _ -> "is cast";
            case GameEvent.Countered _ -> "is countered";
            case GameEvent.Destruction _ -> "is destroyed";
            case GameEvent.Discard _ -> "is discarded";
            case GameEvent.Reveal _ -> "is revealed";
            case GameEvent.TappedForMana _ -> "is tapped for mana";
            default -> "becomes " + newState(event);
        };
    }

    private static String newState(GameEvent event) {
        return switch (event) {
            case GameEvent.BecameTapped _ -> "tapped";
            case GameEvent.BecameUntapped _ -> "untapped";
            case GameEvent.BecameBlocking _ -> "a blocker";
            case GameEvent.BecameBlocked _ -> "blocked";
            case GameEvent.BecameTarget _ -> "a target";
            default -> throw new IllegalStateException("described elsewhere: " + event);
        };
    }
}
