package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.ManaPayment;
import be.imgn.mtg.engine.game.PlayerAction;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.ActiveRule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Coin;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PendingTrigger;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ManaType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Describes the options of a choice, and finds them by their description. */
final class Labels {
    private static final Map<ManaType, String> SYMBOLS = Map.of(
            ManaType.WHITE, "{W}",
            ManaType.BLUE, "{U}",
            ManaType.BLACK, "{B}",
            ManaType.RED, "{R}",
            ManaType.GREEN, "{G}",
            ManaType.COLORLESS, "{C}");

    private final Names names;

    Labels(Names names) {
        this.names = names;
    }

    /** Returns the options that the references mean, in that order. */
    <T> List<T> find(Choice<T> choice, List<Reference> references) {
        var left = new ArrayList<>(choice.options());
        var found = new ArrayList<T>();
        for (var reference : references) {
            var option = find(choice, left, reference);
            left.remove(option);
            found.add(option);
        }
        return found;
    }

    private <T> T find(Choice<T> choice, List<T> left, Reference reference) {
        var board = choice.board();
        var matching = left.stream()
                .filter(option -> matches(option, reference, choice))
                .toList();
        if (matching.isEmpty()) {
            checkExists(reference, board);
            throw new NotPossibleError("%s cannot choose %s for %s, only %s"
                    .formatted(Player.of(choice.player()), reference, choice.question(), describe(choice)));
        }
        var objects = matching.stream()
                .flatMap(option -> object(option, board).stream())
                .toList();
        names.checkAlike(reference, objects, board);
        if (matching.stream().anyMatch(Coin.class::isInstance)
                && matching.stream().distinct().count() > 1) {
            throw new AssertionError("%s can mean several different coins of %s. Say which, as in \"%s\""
                    .formatted(reference, describe(choice), describeOption(matching.getFirst(), choice)));
        }
        if (matching.stream().distinct().count() > 1
                && objects.stream().distinct().count() == 1) {
            throw new AssertionError("%s can mean several of %s. Give a number, as in \"%s: 1\""
                    .formatted(reference, describe(choice), reference));
        }
        return matching.getFirst();
    }

    /** Fails if a test refers to an object that is not in the game at all. */
    private void checkExists(Reference reference, Board board) {
        var isObject = !reference.label().isEmpty()
                || Character.isUpperCase(reference.name().codePointAt(0));
        var exists = Arrays.stream(Player.values())
                        .anyMatch(player -> player.toString().equals(reference.name()))
                || board.objects().stream().anyMatch(object -> names.matches(reference, object, board));
        if (isObject && !exists) {
            throw new AssertionError("There is no %s in the game".formatted(reference));
        }
    }

    <T> List<String> describe(Choice<T> choice) {
        return choice.options().stream()
                .map(option -> describeOption(option, choice))
                .toList();
    }

    private <T> boolean matches(T option, Reference reference, Choice<T> choice) {
        var board = choice.board();
        var object = object(option, board);
        if (reference.name().equals(Integer.toString(choice.options().indexOf(option) + 1))) {
            return choice.question() != Question.MODES || option.equals(Integer.parseInt(reference.name()) - 1);
        }
        return object.map(found -> names.matches(reference, found, board)
                        && (reference.ability() == 0 || isNumber(reference.ability(), option, found, choice)))
                .orElseGet(() -> describeOption(option, choice).equalsIgnoreCase(reference.name())
                        || (option instanceof Coin coin && word(coin.side()).equalsIgnoreCase(reference.name())));
    }

    /** Returns whether an option is the ability of an object with a number, or the option about it with a number. */
    private static <T> boolean isNumber(int number, T option, ObjectView object, Choice<T> choice) {
        if (option instanceof PlayerAction.Activate activate) {
            return Abilities.activated(object).indexOf(activate.ability()) + 1 == number;
        }
        var same = choice.options().stream()
                .filter(other -> object(other, choice.board()).equals(Optional.of(object)))
                .toList();
        // Nothing tells some options apart, such as the triggers of two equal events, so any of them will do.
        return number <= same.size() && same.get(number - 1).equals(option);
    }

    /** Returns the object that an option is about, if it is about one. */
    private static Optional<ObjectView> object(Object option, Board board) {
        return switch (option) {
            case ObjectView object -> Optional.of(object);
            case ObjectId object -> Optional.of(board.known(object));
            case PlayerAction.Activate activate -> Optional.of(board.known(activate.object()));
            case PendingTrigger trigger ->
                Optional.of(board.known(trigger.frame().source()));
            case ActiveRule rule -> Optional.of(board.known(rule.frame().source()));
            case GameEvent event when event.subject() instanceof ObjectId object -> Optional.of(board.known(object));
            default -> Optional.empty();
        };
    }

    private <T> String describeOption(T option, Choice<T> choice) {
        return object(option, choice.board())
                .map(object -> names.describe(object, choice.board()))
                .orElseGet(() -> switch (option) {
                    case PlayerId player -> Player.of(player).toString();
                    case CounterKind kind -> CounterNames.describe(kind);
                    case Enum<?> word -> word(word);
                    case Coin coin -> coin(coin);
                    case TurnPeriod period -> period(period);
                    case ManaPayment payment -> mana(payment.mana());
                    case Integer index when choice.question() == Question.MODES -> Integer.toString(index + 1);
                    default -> Integer.toString(choice.options().indexOf(option) + 1);
                });
    }

    /** A coin is the side that it shows, with whether the player who called the flip won it. */
    @Rule("705.2")
    private static String coin(Coin coin) {
        return word(coin.side())
                + coin.won().map(won -> won ? ", won" : ", lost").orElse("");
    }

    /** A step or phase has the words of a card: "draw step", "combat phase", "main phase". */
    @Rule("500.1")
    private static String period(TurnPeriod period) {
        return switch (period) {
            case TurnPeriod.Step step -> word(step.step()) + " step";
            case TurnPeriod.Phase phase -> word(phase.phase()) + " phase";
            case TurnPeriod.MainPhase _ -> "main phase";
        };
    }

    static String word(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    static String mana(Map<ManaType, Integer> mana) {
        return Arrays.stream(ManaType.values())
                .map(type -> SYMBOLS.getOrDefault(type, "").repeat(mana.getOrDefault(type, 0)))
                .collect(Collectors.joining());
    }

    /** Returns the mana that symbols such as {@code {G}{G}} stand for. */
    static Map<ManaType, Integer> parseMana(String symbols) {
        var mana = new EnumMap<ManaType, Integer>(ManaType.class);
        for (var type : ManaType.values()) {
            var symbol = SYMBOLS.getOrDefault(type, "");
            var count = (symbols.length() - symbols.replace(symbol, "").length()) / symbol.length();
            if (count > 0) {
                mana.put(type, count);
            }
        }
        if (mana(mana).length() != symbols.length()) {
            throw new AssertionError("\"%s\" is not mana, such as {G}{G}".formatted(symbols));
        }
        return mana;
    }
}
