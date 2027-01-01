package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.type.LandType;
import java.util.List;

/** The abilities of an object, as a test names them. */
final class Abilities {
    private Abilities() {}

    static List<Ability.Activated> activated(ObjectView object) {
        return object.characteristics().abilitiesOf(Ability.Activated.class).toList();
    }

    /** Returns the keywords of an object, such as "flying", "islandwalk" or "protection from black". */
    static List<String> keywords(ObjectView object) {
        return object.characteristics()
                .keywords(KeywordAbility.class)
                .map(Abilities::describe)
                .toList();
    }

    @Rule({"702.6a", "702.14a", "702.16a", "702.41a", "702.42a"})
    private static String describe(KeywordAbility keyword) {
        return switch (keyword) {
            case KeywordAbility.Simple simple -> Labels.word(simple);
            case KeywordAbility.Enchant _ -> "enchant";
            case KeywordAbility.Equip _ -> "equip";
            case KeywordAbility.Affinity _ -> "affinity";
            case KeywordAbility.Entwine _ -> "entwine";
            case KeywordAbility.Landwalk(ObjectFilter.OfSubtype(LandType land)) -> Labels.word(land) + "walk";
            case KeywordAbility.Landwalk _ -> "landwalk";
            case KeywordAbility.Protection(ObjectFilter.OfColor(Color color)) ->
                "protection from " + Labels.word(color);
            case KeywordAbility.Protection(ObjectFilter.OfType(var type)) ->
                "protection from " + Labels.word(type) + "s";
            case KeywordAbility.Protection _ -> "protection";
        };
    }
}
