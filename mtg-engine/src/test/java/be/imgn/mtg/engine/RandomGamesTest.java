package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.always;
import static be.imgn.mtg.engine.Models.aura;
import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.legend;
import static be.imgn.mtg.engine.Models.self;
import static be.imgn.mtg.engine.Models.sorcery;
import static be.imgn.mtg.engine.Models.type;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Choice;
import be.imgn.mtg.engine.game.Decisions;
import be.imgn.mtg.engine.game.Game;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.state.Subject;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.ability.TargetSpec;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Plays whole games with random legal decisions, which reach combinations that no other test thinks of. */
@Execution(ExecutionMode.CONCURRENT)
class RandomGamesTest {
    private static final int MOST_ACTIONS = 20_000;

    private static List<CardDefinition> deck() {
        var target = new Selection.Target(0);
        var bolt = instant(new Instructions.Plain(
                List.of(new TargetSpec(Quantity.exactly(1), new TargetKind.AnyTarget())),
                List.of(new Effect.DealDamage(new Selection.This(), Amount.of(3), target))));
        var draw = sorcery(new Effect.Draw(new Selection.You(), Amount.of(2)));
        var pump = aura(
                type(CardType.CREATURE),
                always(new Selection.Attached(), new Modification.AddPowerAndToughness(new Size.Each(Amount.of(2)))));
        var drain = creature(
                2,
                1,
                new Ability.Triggered(
                        EventPattern.dies(self()),
                        new Condition.Always(),
                        Instructions.of(new Effect.LoseLife(new Selection.Each(PlayerGroup.OPPONENTS), Amount.of(1)))));
        var cards = new ArrayList<Nature>();
        cards.addAll(Collections.nCopies(16, basicLand(LandType.FOREST)));
        for (var keyword : KeywordAbility.Simple.values()) {
            cards.add(creature(2, 2, keyword));
        }
        for (var nature : List.of(bolt, draw, pump, drain, legend(3, 3))) {
            cards.addAll(Collections.nCopies(2, nature));
        }
        return cards.stream().map(card -> ((Nature.Card) card).definition()).toList();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @Rule({"104.1", "104.2a"})
    void everyGameEnds(int players) {
        for (var seed = 0; seed < 20; seed++) {
            var game = play(players, seed);

            assertThat(game.outcome()).as("seed %d", seed).isPresent();
        }
    }

    @Test
    void theSameSeedGivesTheSameGame() {
        var first = play(2, 5).board().state();
        var second = play(2, 5).board().state();

        assertThat(first.history()).isEqualTo(second.history()).isNotEmpty();
    }

    private static Game play(int players, long seed) {
        var random = new Random(seed);
        var game = Scenario.start(Collections.nCopies(players, deck()), seed, new RandomDecisions(random));
        for (var i = 0; i < MOST_ACTIONS && game.outcome().isEmpty(); i++) {
            var player = game.priority().orElseThrow();
            var actions = game.actions();
            var action = actions.get(random.nextInt(actions.size()));
            try {
                game.act(player, action);
            } catch (IllegalActionException _) {
                assertThat(game.priority()).contains(player);
            }
        }
        return game;
    }

    private record RandomDecisions(Random random) implements Decisions {
        @Override
        public <T> List<T> choose(Choice<T> choice) {
            var options = new ArrayList<>(choice.options());
            Collections.shuffle(options, random);
            var most = Math.min(choice.maximum(), options.size());
            return options.subList(0, choice.minimum() + random.nextInt(most - choice.minimum() + 1));
        }

        @Override
        public boolean confirm(PlayerId player, Question question, Board board) {
            return random.nextInt(4) == 0;
        }

        @Override
        public int number(PlayerId player, Question question, Board board) {
            return random.nextInt(3);
        }

        @Override
        public Map<ObjectId, Subject> attackers(PlayerId player, Map<ObjectId, List<Subject>> options, Board board) {
            return some(options);
        }

        @Override
        public Map<ObjectId, List<ObjectId>> blockers(
                PlayerId player, Map<ObjectId, List<ObjectId>> options, Board board) {
            var chosen = new LinkedHashMap<ObjectId, List<ObjectId>>();
            some(options).forEach((blocker, attacker) -> chosen.put(blocker, List.of(attacker)));
            return chosen;
        }

        private <T> Map<ObjectId, T> some(Map<ObjectId, List<T>> options) {
            var chosen = new LinkedHashMap<ObjectId, T>();
            options.forEach((creature, others) -> {
                if (random.nextBoolean()) {
                    chosen.put(creature, others.get(random.nextInt(others.size())));
                }
            });
            return chosen;
        }

        @Override
        public Map<Subject, Integer> assignDamage(
                PlayerId player, ObjectView creature, int damage, List<Subject> recipients, Board board) {
            return Map.of(recipients.get(random.nextInt(recipients.size())), damage);
        }

        @Override
        public Named name(PlayerId player, Board board) {
            var names = board.objects().stream()
                    .filter(object -> object.object().nature() instanceof Nature.Card)
                    .flatMap(object -> object.characteristics().names().stream())
                    .distinct()
                    .toList();
            return names.get(random.nextInt(names.size()));
        }

        @Override
        public Map<Subject, Integer> divide(PlayerId player, int total, List<Subject> among, Board board) {
            var division = new LinkedHashMap<Subject, Integer>();
            among.forEach(target -> division.put(target, 1));
            for (var i = among.size(); i < total; i++) {
                division.merge(among.get(random.nextInt(among.size())), 1, Integer::sum);
            }
            return division;
        }
    }
}
