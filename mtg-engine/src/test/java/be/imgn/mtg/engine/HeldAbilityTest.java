package be.imgn.mtg.engine;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.value.Condition;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HeldAbilityTest {
    /** Some are evasion abilities, which are static abilities too. */
    @ParameterizedTest
    @EnumSource
    @Rule({"113.3d", "509.1b", "702.1"})
    void aSimpleKeywordStandsForAStaticAbility(KeywordAbility.Simple keyword) {
        assertThat(new HeldAbility(keyword, 0).meaning()).singleElement().isInstanceOf(Ability.Static.class);
    }

    @Test
    @Rule({"702.12a", "702.12b"})
    void aKeywordStandsForItsEffects() {
        assertThat(new HeldAbility(KeywordAbility.Simple.INDESTRUCTIBLE, 0).meaning())
                .containsExactly(new Ability.Static(
                        new Condition.Always(), new Continuous.CantBeDestroyed(ObjectFilter.self())));
    }

    @Test
    @Rule("113.3")
    void anAbilityWrittenInFullStandsForItself() {
        var ability = new Ability.Static(new Condition.Always(), List.of());
        assertThat(new HeldAbility(ability, 0).meaning()).containsExactly(ability);
    }
}
