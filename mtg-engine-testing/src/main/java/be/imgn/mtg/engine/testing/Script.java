package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.card.Named;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Decides what a test prepared, and fails for any decision that the test does not mention. */
final class Script implements Decisions {
    private final Names names;
    private final Labels labels;
    private final List<Answer> answers = new ArrayList<>();

    Script(Names names) {
        this.names = names;
        this.labels = new Labels(names);
    }

    /** Uses answers while something happens. Each of them must be needed. */
    void during(List<Answer> newAnswers, Runnable action) {
        during(newAnswers, () -> {
            action.run();
            return true;
        });
    }

    /** Uses answers while something is created. Each of them must be needed. */
    <T> T during(List<Answer> newAnswers, Supplier<T> action) {
        answers.clear();
        newAnswers.forEach(answer -> answers.addAll(answer.parts()));
        var result = action.get();
        if (!answers.isEmpty()) {
            throw new AssertionError("Nobody had to decide this: " + answers);
        }
        return result;
    }

    private Optional<Answer.Reply> take(Predicate<Answer> isMeant) {
        var found = answers.stream().filter(isMeant).findFirst();
        found.ifPresent(answers::remove);
        return found.map(Answer::reply);
    }

    private Optional<Answer.Reply> take(PlayerId player, Question question, Board board) {
        var decider = decider(player, board);
        return take(answer -> answer.answers(decider, player, question));
    }

    private Optional<Answer.Reply> take(PlayerId player, Class<? extends Answer.Reply> kind, Board board) {
        var decider = decider(player, board);
        return take(answer -> answer.isFrom(decider, player) && kind.isInstance(answer.reply()));
    }

    /** Takes the answers of a kind that belong together, such as all blocks. */
    private <R extends Answer.Reply> List<R> takeAll(PlayerId player, Class<R> kind, Board board) {
        var decider = decider(player, board);
        var taken = answers.stream()
                .filter(answer -> kind.isInstance(answer.reply()) && answer.isFrom(decider, player))
                .toList();
        answers.removeAll(taken);
        return taken.stream().map(answer -> kind.cast(answer.reply())).toList();
    }

    /** Returns who makes the decisions of a player: the player who controls them, or the player. */
    @Rule("724.5")
    private static PlayerId decider(PlayerId player, Board board) {
        return board.state().decider(player);
    }

    /** Names who decides: a player, or the player who controls them. */
    private static String who(PlayerId player, Board board) {
        var decider = decider(player, board);
        return decider.equals(player)
                ? Player.of(player).toString()
                : "%s, who controls %s,".formatted(Player.of(decider), Player.of(player));
    }

    private static AssertionError unanswered(PlayerId player, Board board, Object question, Object options) {
        return new AssertionError(
                "The test does not say what %s decides for %s: %s".formatted(who(player, board), question, options));
    }

    @Override
    public <T> List<T> choose(Choice<T> choice) {
        var reply = take(choice.player(), choice.question(), choice.board());
        if (reply.orElse(null) instanceof Answer.Reply.Options options) {
            return labels.find(choice, options.options());
        }
        return switch (choice.question()) {
            case MANA_ABILITY -> List.of();
            case COST_ORDER -> choice.options();
            default -> throw unanswered(choice.player(), choice.board(), choice.question(), labels.describe(choice));
        };
    }

    /** Checks the answer to a question that turned out to have only one. */
    @Override
    public <T> void noChoice(Choice<T> choice) {
        // A single replacement effect just applies, sometimes to an object that does not exist yet.
        if (choice.options().isEmpty() || choice.question() == Question.REPLACEMENT) {
            return;
        }
        var reply = take(choice.player(), choice.question(), choice.board());
        if (reply.orElse(null) instanceof Answer.Reply.Options options
                && labels.find(choice, options.options()).size()
                        != choice.options().size()) {
            throw new NotPossibleError("%s must choose all of %s for %s"
                    .formatted(who(choice.player(), choice.board()), labels.describe(choice), choice.question()));
        }
    }

    @Override
    public boolean confirm(PlayerId player, Question question, Board board) {
        if (take(player, question, board).orElse(null) instanceof Answer.Reply.Confirmation confirmation) {
            return confirmation.agreed();
        }
        throw unanswered(
                player,
                board,
                question,
                switch (question) {
                    case STOP -> "stopping() or continuing()";
                    case GUESS -> "guessing(true) or guessing(false)";
                    default -> "accepting() or declining()";
                });
    }

    @Override
    public int number(PlayerId player, Question question, Board board) {
        if (take(player, question, board).orElse(null) instanceof Answer.Reply.Amount number) {
            return number.number();
        }
        throw unanswered(player, board, question, "a number");
    }

    @Override
    public Map<ObjectId, Subject> attackers(PlayerId player, Map<ObjectId, List<Subject>> options, Board board) {
        var attacks = new LinkedHashMap<ObjectId, Subject>();
        for (var attack : takeAll(player, Answer.Reply.Attack.class, board)) {
            for (var name : attack.attackers()) {
                var attacker = creature(player, name, options.keySet(), attacks.keySet(), "attack", board);
                var attackable = options.getOrDefault(attacker, List.of());
                var attacked = attack.attacked().<Subject>map(Player::id).orElseGet(() -> {
                    if (attackable.size() == 1) {
                        return attackable.getFirst();
                    }
                    throw unanswered(player, board, "whom " + name + " attacks", attackable);
                });
                attacks.put(attacker, attacked);
            }
        }
        return attacks;
    }

    @Override
    public Map<ObjectId, List<ObjectId>> blockers(PlayerId player, Map<ObjectId, List<ObjectId>> options, Board board) {
        var blocks = new LinkedHashMap<ObjectId, List<ObjectId>>();
        for (var block : takeAll(player, Answer.Reply.Block.class, board)) {
            var blocker = creature(player, block.blocker(), options.keySet(), blocks.keySet(), "block", board);
            var attackers = new ArrayList<ObjectId>();
            for (var attacker : block.attackers()) {
                var blockable = options.getOrDefault(blocker, List.of());
                attackers.add(creature(player, attacker, blockable, attackers, "block with " + block.blocker(), board));
            }
            blocks.put(blocker, attackers);
        }
        return blocks;
    }

    /** Finds a creature that can attack, block or be blocked. */
    private ObjectId creature(
            PlayerId player,
            Reference name,
            Collection<ObjectId> possible,
            Collection<ObjectId> used,
            String what,
            Board board) {
        var permanents = board.objects().stream()
                .filter(object -> object.object().isPermanent())
                .toList();
        var candidates = permanents.stream()
                .filter(object -> possible.contains(object.id()) && !used.contains(object.id()))
                .toList();
        if (candidates.stream().noneMatch(object -> names.matches(name, object, board))) {
            names.find(name, permanents, "on the battlefield", board);
            throw new NotPossibleError("%s cannot %s: %s is not among %s"
                    .formatted(who(player, board), what, name, names.describeAll(candidates, board)));
        }
        return names.find(name, candidates, "that can " + what, board).id();
    }

    @Override
    public Map<Subject, Integer> assignDamage(
            PlayerId player, ObjectView creature, int damage, List<Subject> recipients, Board board) {
        var decider = decider(player, board);
        var reply = take(answer -> answer.isFrom(decider, player)
                && answer.reply() instanceof Answer.Reply.Assignment assignment
                && names.matches(assignment.creature(), creature, board));
        if (reply.orElse(null) instanceof Answer.Reply.Assignment assignment) {
            return divided(assignment.portions(), recipients, board);
        }
        throw unanswered(
                player,
                board,
                "the %d damage of %s".formatted(damage, names.describe(creature, board)),
                describe(recipients, board));
    }

    @Override
    public Named name(PlayerId player, Board board) {
        if (take(player, Answer.Reply.CardName.class, board).orElse(null) instanceof Answer.Reply.CardName name) {
            return new Named(name.name());
        }
        throw unanswered(player, board, "the name of a card", "naming(...)");
    }

    @Override
    public Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among, Board board) {
        if (take(player, Answer.Reply.Division.class, board).orElse(null) instanceof Answer.Reply.Division division) {
            return divided(division.portions(), among, board);
        }
        throw unanswered(player, board, "how to divide " + total, describe(among, board));
    }

    private Map<Subject, Integer> divided(List<Portion> portions, List<Subject> recipients, Board board) {
        var division = new LinkedHashMap<Subject, Integer>();
        for (var portion : portions) {
            var recipient = recipients.stream()
                    .filter(subject -> !division.containsKey(subject) && isMeant(portion.recipient(), subject, board))
                    .findFirst()
                    .orElseThrow(() -> new NotPossibleError(
                            "%s is not among %s".formatted(portion.recipient(), describe(recipients, board))));
            division.put(recipient, portion.amount());
        }
        return division;
    }

    private boolean isMeant(Reference reference, Subject subject, Board board) {
        return switch (subject) {
            case PlayerId player -> Player.of(player).toString().equals(reference.name());
            case ObjectId object -> names.matches(reference, board.known(object), board);
        };
    }

    private List<String> describe(List<Subject> subjects, Board board) {
        return subjects.stream().map(subject -> names.describe(subject, board)).toList();
    }
}
