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
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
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

    private ObjectId attacker(int power, int toughness, Ability... abilities) {
        var attacker = scenario.permanent(ALICE, creature(power, toughness, abilities));
        scenario.attack(attacker, BOB);
        return attacker;
    }

    private ObjectId blocker(ObjectId attacker, int power, int toughness, Ability... abilities) {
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
                scenario.hand(ALICE, instant(new Effect.LoseLife(new Selection.Each(PlayerGroup.ALL), Amount.of(20)))));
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
                        permanents(new ObjectFilter.ControlledBy(new Selection.Each(PlayerGroup.OPPONENTS))))));
        scenario.passUntil(TurnPart.DECLARE_BLOCKERS);
        scenario.resolve(ALICE, removal);
        scenario.passUntil(TurnPart.END_OF_COMBAT);

        assertThat(scenario.isOnBattlefield(blocker)).isFalse();
        assertThat(scenario.life(BOB)).isEqualTo(20);
    }
}
