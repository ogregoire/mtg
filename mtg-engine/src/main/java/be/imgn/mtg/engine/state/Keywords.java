package be.imgn.mtg.engine.state;

import static be.imgn.gaia.core.collect.Maps.mapCopy;
import static java.util.Objects.requireNonNull;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.ActivationLimit;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** What keywords stand for. */
@Rule("702.1")
final class Keywords {
    private static final ObjectFilter SELF = ObjectFilter.self();

    private static final Map<KeywordAbility.Simple, List<Ability>> SIMPLE =
            mapCopy(Arrays.stream(KeywordAbility.Simple.values())
                    .collect(Collectors.toMap(keyword -> keyword, keyword -> List.of(fixed(effects(keyword))))));

    private Keywords() {}

    /** Returns the abilities that a keyword stands for, in the categories that its rule gives them. */
    @Rule({"113.3", "702.5a", "702.6a", "702.14a", "702.16b", "702.16e", "702.16f", "702.41a", "702.42a"})
    static List<Ability> meaning(KeywordAbility keyword) {
        return switch (keyword) {
            case KeywordAbility.Simple simple -> requireNonNull(SIMPLE.get(simple));
            case KeywordAbility.Protection protection ->
                List.of(fixed(List.of(
                        new Continuous.CantBeTargeted(SELF, protection.quality()),
                        new Continuous.CantBeBlocked(SELF, new Blockers.Matching(protection.quality())),
                        new Continuous.Prevent(
                                new EventPattern.DealsDamage(
                                        protection.quality(), new Objects(Zone.BATTLEFIELD, SELF), DamageKind.ANY),
                                new Prevented.All(),
                                Uses.ALWAYS))));
            case KeywordAbility.Equip equip -> List.of(equip(equip));
            // Targeting, blocking and casting ask for these keywords, and apply them.
            case KeywordAbility.Enchant _,
                    KeywordAbility.Landwalk _,
                    KeywordAbility.Affinity _,
                    KeywordAbility.Entwine _ -> List.of(fixed(List.of()));
        };
    }

    /** "[Cost]: Attach this permanent to target creature you control. Activate only as a sorcery." */
    @Rule("702.6a")
    private static Ability equip(KeywordAbility.Equip equip) {
        var creature = new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        new ObjectFilter.OfType(CardType.CREATURE),
                        new ObjectFilter.ControlledBy(new Selection.You()))));
        return new Ability.Activated(
                equip.cost(),
                new Instructions.Plain(
                        List.of(new Target(Amount.of(1), creature)),
                        List.of(new Effect.Attach(new Selection.This(), new Selection.Subject(0)))),
                List.of(new ActivationLimit.AsSorcery()));
    }

    private static Ability fixed(List<Continuous> effects) {
        return new Ability.Static(new Condition.Always(), effects);
    }

    /**
     * Returns the effects of a keyword that is a static ability. It has none if it changes the rules for combat, damage
     * or casting, because the code for these asks for the keyword.
     */
    @Rule({"702.9b", "702.11b", "702.12b", "702.18a", "702.36b", "702.111b"})
    private static List<Continuous> effects(KeywordAbility.Simple keyword) {
        return switch (keyword) {
            case MENACE ->
                List.of(new Continuous.CantBeBlocked(SELF, new Blockers.Except(new Blockers.AtLeast(Amount.of(2)))));
            case FLYING ->
                List.of(onlyBlockedBy(
                        new ObjectFilter.WithKeyword(KeywordAbility.Simple.FLYING),
                        new ObjectFilter.WithKeyword(KeywordAbility.Simple.REACH)));
            case FEAR ->
                List.of(onlyBlockedBy(
                        new ObjectFilter.OfType(CardType.ARTIFACT), new ObjectFilter.OfColor(Color.BLACK)));
            case HEXPROOF ->
                List.of(new Continuous.CantBeTargeted(
                        SELF, new ObjectFilter.ControlledBy(new Selection.EachPlayer(PlayerGroup.OPPONENTS))));
            case SHROUD -> List.of(new Continuous.CantBeTargeted(SELF, new ObjectFilter.Any()));
            case INDESTRUCTIBLE -> List.of(new Continuous.CantBeDestroyed(SELF));
            case DEATHTOUCH, DEFENDER, DOUBLE_STRIKE, FIRST_STRIKE, FLASH, HASTE, LIFELINK, REACH, TRAMPLE, VIGILANCE ->
                List.of();
        };
    }

    private static Continuous onlyBlockedBy(ObjectFilter... blockers) {
        return new Continuous.CantBeBlocked(
                SELF, new Blockers.Except(new Blockers.Matching(new ObjectFilter.AnyOf(List.of(blockers)))));
    }
}
