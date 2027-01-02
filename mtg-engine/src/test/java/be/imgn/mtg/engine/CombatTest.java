package be.imgn.mtg.engine;

import static be.imgn.mtg.engine.Models.basicLand;
import static be.imgn.mtg.engine.Models.creature;
import static be.imgn.mtg.engine.Models.instant;
import static be.imgn.mtg.engine.Models.permanents;
import static be.imgn.mtg.engine.Models.self;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.IllegalActionException;
import be.imgn.mtg.engine.game.Outcome;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Stat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CombatTest {
    private static final PlayerId ALICE = Scenario.ALICE;
    private static final PlayerId BOB = Scenario.BOB;

    private final Scenario scenario = new Scenario();

    private void fight() {
        scenario.passUntil(TurnPart.DECLARE_ATTACKERS);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
    }

    private ObjectId attacker(int power, int toughness, WrittenAbility... abilities) {
        var attacker = scenario.permanent(ALICE, creature(power, toughness, abilities));
        scenario.attack(attacker, BOB);
        return attacker;
    }

    private ObjectId blocker(ObjectId attacker, int power, int toughness, WrittenAbility... abilities) {
        var blocker = scenario.permanent(BOB, creature(power, toughness, abilities));
        scenario.block(blocker, attacker);
        return blocker;
    }

    @Test
    @Rule({"508.1f", "510.1b", "510.2", "120.3a"})
    void anUnblockedAttackerTapsAndDamagesThePlayer() {
        var bear = attacker(2, 2);
        fight();

        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.find(bear).orElseThrow().object().status().tapped()).isTrue();
        scenario.passAll();
        assertThat(scenario.find(bear).orElseThrow().object().status().combat()).isEmpty();
    }

    @Test
    @Rule({"302.6", "702.10b"})
    void aNewCreatureCannotAttackWithoutHaste() {
        var sick = scenario.put(Zone.BATTLEFIELD, ALICE, creature(2, 2));
        scenario.attack(sick, BOB);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(20);

        var hasty = new Scenario();
        hasty.attack(hasty.put(Zone.BATTLEFIELD, ALICE, creature(2, 2, KeywordAbility.Simple.HASTE)), BOB);
        hasty.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(hasty.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"702.3b", "508.1c"})
    void aDefenderCannotAttack() {
        attacker(2, 2, KeywordAbility.Simple.DEFENDER);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(20);

        var other = new Scenario();
        other.attack(other.permanent(ALICE, creature(2, 2, KeywordAbility.Simple.DEFENDER)), BOB);
        other.permanent(ALICE, creature(1, 1));
        assertThatThrownBy(() -> other.passUntil(TurnPart.END_OF_COMBAT)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule("508.1d")
    void aCreatureThatMustAttackCannotStayBack() {
        scenario.permanent(
                ALICE, creature(2, 2, new Ability.Static(new Condition.Always(), new Continuous.MustAttack(self()))));
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule({"510.1c", "510.1d", "704.5g"})
    void aBlockedCreatureTradesAndThePlayerIsSafe() {
        var attacker = attacker(2, 2, KeywordAbility.Simple.VIGILANCE);
        var blocker = blocker(attacker, 2, 2);
        fight();

        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(20);
        assertThat(scenario.size(Zone.GRAVEYARD, ALICE)).isEqualTo(1);
    }

    @Test
    @Rule({"702.20b", "508.1f"})
    void vigilanceKeepsAnAttackerUntapped() {
        var attacker = attacker(2, 2, KeywordAbility.Simple.VIGILANCE);
        fight();
        assertThat(scenario.find(attacker).orElseThrow().object().status().tapped())
                .isFalse();
    }

    @Test
    @Rule({"510.4", "702.7b"})
    void firstStrikeKillsBeforeTheOtherDealsDamage() {
        var attacker = attacker(2, 1, KeywordAbility.Simple.FIRST_STRIKE);
        var blocker = blocker(attacker, 2, 2);
        fight();

        assertThat(scenario.isOnBattlefield(attacker)).isTrue();
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
    }

    @Test
    @Rule({"510.4", "702.4b"})
    void doubleStrikeDealsDamageTwice() {
        attacker(2, 2, KeywordAbility.Simple.DOUBLE_STRIKE);
        attacker(1, 1);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(15);
    }

    @Test
    @Rule({"702.19b", "510.1e"})
    void trampleNeedsLethalDamageFirst() {
        var attacker = attacker(5, 5, KeywordAbility.Simple.TRAMPLE);
        var blocker = blocker(attacker, 0, 2);
        scenario.assign(attacker, Map.of(blocker, 1, BOB, 4));
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);

        scenario.assign(attacker, Map.of(blocker, 2, BOB, 3));
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.life(BOB)).isEqualTo(17);
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
    }

    /**
     * "Whenever this creature deals combat damage": the text names no recipient, and all combat damage is dealt at
     * once, so that what a trampling creature deals to its blocker and to the player is one event and one trigger.
     */
    @Test
    @Rule({"510.2", "603.2c", "702.19b"})
    void combatDamageToABlockerAndAPlayerAtOnceTriggersOnce() {
        var gain = new Ability.Triggered(
                new EventPattern.DealsDamage(self(), DamageRecipients.Anything.ANYTHING, DamageKind.COMBAT),
                new Condition.Always(),
                Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        var attacker = attacker(5, 5, KeywordAbility.Simple.TRAMPLE, gain);
        var blocker = blocker(attacker, 0, 2);
        scenario.assign(attacker, Map.of(blocker, 2, BOB, 3));
        fight();

        assertThat(scenario.life(BOB)).isEqualTo(17);
        assertThat(scenario.life(ALICE)).isEqualTo(21);
    }

    @Test
    @Rule({"702.2b", "702.2c", "704.5h"})
    void oneDamageWithDeathtouchIsLethal() {
        var attacker = attacker(3, 3, KeywordAbility.Simple.TRAMPLE, KeywordAbility.Simple.DEATHTOUCH);
        var blocker = blocker(attacker, 0, 9);
        scenario.assign(attacker, Map.of(blocker, 1, BOB, 2));
        fight();

        assertThat(scenario.life(BOB)).isEqualTo(18);
        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
    }

    @Test
    @Rule({"702.15b", "120.3f"})
    void lifelinkGainsLife() {
        attacker(3, 3, KeywordAbility.Simple.LIFELINK);
        fight();
        assertThat(scenario.life(ALICE)).isEqualTo(23);
    }

    @Test
    @Rule({"702.9b", "702.17b"})
    void onlyFlyingAndReachBlockFlying() {
        var flyer = attacker(2, 2, KeywordAbility.Simple.FLYING);
        blocker(flyer, 2, 2);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(18);

        var reaching = new Scenario();
        var other = reaching.permanent(ALICE, creature(2, 2, KeywordAbility.Simple.FLYING));
        reaching.attack(other, BOB);
        reaching.block(reaching.permanent(BOB, creature(2, 2, KeywordAbility.Simple.REACH)), other);
        reaching.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(reaching.isOnBattlefield(other)).isFalse();
    }

    @Test
    @Rule("702.111b")
    void oneCreatureCannotBlockMenace() {
        var attacker = attacker(2, 2, KeywordAbility.Simple.MENACE);
        blocker(attacker, 1, 1);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);

        blocker(attacker, 1, 1);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.battlefield(BOB)).hasSize(1);
    }

    @Test
    @Rule("509.1b")
    void twoCreaturesCannotBlockACreatureThatOnlyOneCanBlock() {
        var lone = rule(new Continuous.CantBeBlocked(self(), new Blockers.MoreThan(Amount.of(1))));
        var attacker = scenario.permanent(ALICE, creature(2, 2, lone));
        scenario.attack(attacker, BOB);
        scenario.block(scenario.permanent(BOB, creature(1, 1)), attacker);
        var second = scenario.permanent(BOB, creature(1, 1));
        scenario.block(second, attacker);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule("509.1b")
    void oneCreatureBlocksACreatureThatOnlyOneCanBlock() {
        var lone = rule(new Continuous.CantBeBlocked(self(), new Blockers.MoreThan(Amount.of(1))));
        var attacker = scenario.permanent(ALICE, creature(2, 2, lone));
        scenario.attack(attacker, BOB);
        scenario.block(scenario.permanent(BOB, creature(1, 1)), attacker);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule("509.1b")
    void aNumberOfCreaturesOrMoreCannotBlockTogether() {
        var few = rule(new Continuous.CantBeBlocked(self(), new Blockers.AtLeast(Amount.of(2))));
        var attacker = scenario.permanent(ALICE, creature(2, 2, few));
        scenario.attack(attacker, BOB);
        scenario.block(scenario.permanent(BOB, creature(1, 1)), attacker);
        var second = scenario.permanent(BOB, creature(1, 1));
        scenario.block(second, attacker);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule("509.1b")
    void fewerCreaturesThanTheNumberBlock() {
        var few = rule(new Continuous.CantBeBlocked(self(), new Blockers.AtLeast(Amount.of(2))));
        var attacker = scenario.permanent(ALICE, creature(2, 2, few));
        scenario.attack(attacker, BOB);
        scenario.block(scenario.permanent(BOB, creature(1, 1)), attacker);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    @Test
    @Rule("702.14c")
    void landwalkNeedsALandOfTheDefender() {
        var attacker = attacker(2, 2, new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(LandType.FOREST)));
        blocker(attacker, 2, 2);
        scenario.permanent(ALICE, basicLand(LandType.FOREST));
        fight();
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();

        var walking = new Scenario();
        var walker = walking.permanent(
                ALICE, creature(2, 2, new KeywordAbility.Landwalk(new ObjectFilter.OfSubtype(LandType.FOREST))));
        walking.attack(walker, BOB);
        walking.permanent(BOB, basicLand(LandType.FOREST));
        walking.block(walking.permanent(BOB, creature(2, 2)), walker);
        walking.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(walking.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"702.16e", "702.16f"})
    void protectionPreventsDamageAndBlocks() {
        var attacker = attacker(2, 2);
        var protection = new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.GREEN));
        var blocker = blocker(attacker, 2, 2, protection);
        fight();
        assertThat(scenario.isOnBattlefield(attacker)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isTrue();

        var other = new Scenario();
        var protectedAttacker = other.permanent(ALICE, creature(2, 2, protection));
        other.attack(protectedAttacker, BOB);
        other.block(other.permanent(BOB, creature(2, 2)), protectedAttacker);
        other.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(other.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"104.2a", "704.5a"})
    void aPlayerWithoutLifeLoses() {
        attacker(20, 20);
        fight();
        assertThat(scenario.game().outcome()).contains(new Outcome.Won(ALICE));
        assertThat(scenario.game().priority()).isEmpty();
    }

    @Test
    @Rule("104.4a")
    void playersWhoLoseTogetherDraw() {
        scenario.resolve(
                ALICE,
                scenario.hand(
                        ALICE, instant(new Effect.LoseLife(new Selection.EachPlayer(PlayerGroup.ALL), Amount.of(20)))));
        assertThat(scenario.game().outcome()).contains(new Outcome.Draw());
    }

    @Test
    @Rule({"506.4", "509.1h", "510.1c"})
    void anAttackerStaysBlockedWithoutItsBlocker() {
        var attacker = attacker(2, 2);
        var blocker = blocker(attacker, 2, 2);
        var removal = scenario.hand(
                ALICE,
                instant(new Effect.Destroy(
                        permanents(new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS))))));
        scenario.passUntil(TurnPart.DECLARE_BLOCKERS);
        scenario.resolve(ALICE, removal);
        scenario.passUntil(TurnPart.END_OF_COMBAT);

        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }

    private static Ability rule(Continuous effect) {
        return new Ability.Static(new Condition.Always(), effect);
    }

    private static Condition unless(Condition condition) {
        return new Condition.Unless(condition);
    }

    private static Condition exists(ObjectFilter... filters) {
        return new Condition.Compare(
                new Amount.Count(new Objects(Zone.BATTLEFIELD, new ObjectFilter.AllOf(List.of(filters)))),
                Comparison.AT_LEAST,
                Amount.of(1));
    }

    private static ObjectFilter stronger() {
        return new ObjectFilter.WithStat(
                Stat.POWER, Comparison.GREATER, new Amount.StatOf(Stat.POWER, new Selection.This()));
    }

    @Test
    @Rule({"508.1c", "509.1b"})
    void aCreatureNeedsAStrongerCompanion() {
        var attacks = rule(new Continuous.CantAttack(self(), unless(exists(ObjectFilter.State.ATTACKING, stronger()))));
        var alone = scenario.permanent(ALICE, creature(4, 4, attacks));
        scenario.attack(alone, BOB);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
        scenario.attack(scenario.permanent(ALICE, creature(5, 5)), BOB);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(11);
    }

    @Test
    @Rule({"508.1c", "508.5"})
    void aCreatureNeedsALandOfTheDefendingPlayer() {
        var island = new ObjectFilter.OfSubtype(LandType.ISLAND);
        var monster = creature(
                6,
                6,
                rule(new Continuous.CantAttack(
                        self(),
                        unless(exists(island, new ObjectFilter.ControlledBy(new Selection.DefendingPlayer()))))));
        scenario.attack(scenario.permanent(ALICE, monster), BOB);
        scenario.permanent(ALICE, basicLand(LandType.ISLAND));
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
        scenario.permanent(BOB, basicLand(LandType.ISLAND));
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(14);
    }

    @Test
    @Rule({"508.1c", "508.1d"})
    void aRequirementNeverForcesAForbiddenAttack() {
        var must = rule(new Continuous.MustAttack(self()));
        var cant = rule(new Continuous.CantAttack(self(), unless(exists(ObjectFilter.State.ATTACKING, stronger()))));
        scenario.permanent(ALICE, creature(4, 4, must, cant));
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(20);

        var other = new Scenario();
        other.permanent(ALICE, creature(4, 4, must, cant));
        other.permanent(ALICE, creature(5, 5));
        assertThatThrownBy(() -> other.passUntil(TurnPart.END_OF_COMBAT)).isInstanceOf(IllegalActionException.class);
    }

    @Test
    @Rule("509.1c")
    void everyCreatureThatCanBlockTheLureDoes() {
        var lure = scenario.permanent(
                ALICE, creature(2, 2, rule(new Continuous.MustBlock(new ObjectFilter.Any(), self()))));
        scenario.attack(lure, BOB);
        var first = scenario.permanent(BOB, creature(1, 1));
        var second = scenario.permanent(BOB, creature(1, 1));
        scenario.block(first, lure);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
        scenario.block(second, lure);
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.isOnBattlefield(lure)).isFalse();
    }

    @Test
    @Rule("509.1c")
    void aLureWithMenaceNeedsNotBeBlockedByOneCreature() {
        var lure = creature(
                2, 2, rule(new Continuous.MustBlock(new ObjectFilter.Any(), self())), KeywordAbility.Simple.MENACE);
        scenario.attack(scenario.permanent(ALICE, lure), BOB);
        scenario.permanent(BOB, creature(1, 1));
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(18);
    }

    @Test
    @Rule({"509.1a", "509.3a", "509.3b", "510.1d"})
    void aCreatureBlocksTwoAttackers() {
        var more = rule(new Continuous.AdditionalBlocks(self(), Amount.of(1)));
        var gain = new Ability.Triggered(
                new EventPattern.BecomesBlocking(self()),
                new Condition.Always(),
                Instructions.of(new Effect.GainLife(new Selection.You(), Amount.of(1))));
        var first = scenario.permanent(ALICE, creature(2, 2));
        var second = scenario.permanent(ALICE, creature(2, 2));
        var third = scenario.permanent(ALICE, creature(2, 2));
        List.of(first, second, third).forEach(attacker -> scenario.attack(attacker, BOB));
        var blocker = scenario.permanent(BOB, creature(4, 5, more, gain));
        scenario.block(blocker, first, second, third);
        assertThatThrownBy(this::fight).isInstanceOf(IllegalActionException.class);
        scenario.block(blocker, first, second);
        scenario.assign(blocker, Map.of(first, 2, second, 2));
        scenario.passUntil(TurnPart.END_OF_COMBAT);
        assertThat(scenario.isOnBattlefield(first)).isFalse();
        assertThat(scenario.isOnBattlefield(second)).isFalse();
        assertThat(scenario.isOnBattlefield(blocker)).isTrue();
        assertThat(scenario.life(BOB)).isEqualTo(19);
    }

    @Test
    @Rule({"609.4", "702.3b"})
    void aDefenderAttacksWithPermission() {
        var wall = scenario.permanent(ALICE, creature(3, 3, KeywordAbility.Simple.DEFENDER));
        scenario.permanent(ALICE, creature(1, 1, rule(new Continuous.AttackDespiteDefender(new ObjectFilter.Any()))));
        scenario.attack(wall, BOB);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(17);
    }

    @Test
    @Rule({"510.1b", "609.4"})
    void aBlockedCreatureAssignsItsDamageAsThoughUnblocked() {
        var attacker = scenario.permanent(ALICE, creature(7, 7, rule(new Continuous.MayAssignAsUnblocked(self()))));
        var blocker = scenario.permanent(BOB, creature(1, 1));
        scenario.attack(attacker, BOB);
        scenario.block(blocker, attacker);
        scenario.agree(Question.ASSIGN_AS_UNBLOCKED);
        fight();
        assertThat(scenario.life(BOB)).isEqualTo(13);
        assertThat(scenario.isOnBattlefield(blocker)).isTrue();
    }
}
