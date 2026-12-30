package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.type.CardType;
import java.util.List;

/** What keyword abilities mean, as far as other effects can express it. */
@Rule("702.1")
final class Keywords {
    private static final ObjectFilter SELF = ObjectFilter.self();

    private Keywords() {}

    /** Returns the effects of a keyword. The other keywords change the rules for combat, damage or casting there. */
    @Rule({"702.9b", "702.11b", "702.12b", "702.16b", "702.16e", "702.16f", "702.18a", "702.36b", "702.111b"})
    static List<Continuous> effects(KeywordAbility keyword) {
        return switch (keyword) {
            case KeywordAbility.Simple simple -> effects(simple);
            case KeywordAbility.Protection protection ->
                List.of(
                        new Continuous.CantBeTargeted(SELF, protection.quality()),
                        new Continuous.CantBlock(protection.quality(), SELF),
                        new Continuous.Replace(
                                new EventPattern.DamageToObject(protection.quality(), SELF, DamageKind.ANY),
                                new Replacement.PreventDamage(),
                                Uses.ALWAYS));
            case KeywordAbility.Enchant _, KeywordAbility.Landwalk _ -> List.of();
        };
    }

    private static List<Continuous> effects(KeywordAbility.Simple keyword) {
        return switch (keyword) {
            case MENACE -> List.of(new Continuous.NeedBlockers(SELF, 2));
            case FLYING ->
                List.of(onlyBlockedBy(
                        new ObjectFilter.WithKeyword(KeywordAbility.Simple.FLYING),
                        new ObjectFilter.WithKeyword(KeywordAbility.Simple.REACH)));
            case FEAR ->
                List.of(onlyBlockedBy(
                        new ObjectFilter.OfType(CardType.ARTIFACT), new ObjectFilter.OfColor(Color.BLACK)));
            case HEXPROOF ->
                List.of(new Continuous.CantBeTargeted(
                        SELF, new ObjectFilter.ControlledBy(new Selection.Each(PlayerGroup.OPPONENTS))));
            case SHROUD -> List.of(new Continuous.CantBeTargeted(SELF, new ObjectFilter.Any()));
            case INDESTRUCTIBLE -> List.of(new Continuous.CantBeDestroyed(SELF));
            case DEATHTOUCH, DEFENDER, DOUBLE_STRIKE, FIRST_STRIKE, FLASH, HASTE, LIFELINK, REACH, TRAMPLE, VIGILANCE ->
                List.of();
        };
    }

    private static Continuous onlyBlockedBy(ObjectFilter... blockers) {
        return new Continuous.CantBlock(new ObjectFilter.Not(new ObjectFilter.AnyOf(List.of(blockers))), SELF);
    }
}
