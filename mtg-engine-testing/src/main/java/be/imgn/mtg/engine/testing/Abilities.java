package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.type.LandType;
import java.util.List;
import java.util.stream.Stream;

/** The abilities of an object, as a test names them. */
final class Abilities {
    private Abilities() {}

    static List<Ability.Activated> activated(ObjectView object) {
        return object.characteristics().abilities().stream()
                .flatMap(held ->
                        held.ability() instanceof Ability.Activated activated ? Stream.of(activated) : Stream.empty())
                .toList();
    }

    /** Returns the keywords of an object, such as "flying", "islandwalk" or "protection from black". */
    static List<String> keywords(ObjectView object) {
        return object.characteristics().abilities().stream()
                .flatMap(held -> held.ability() instanceof KeywordAbility keyword
                        ? Stream.of(describe(keyword))
                        : Stream.empty())
                .toList();
    }

    @Rule({"702.14a", "702.16a"})
    private static String describe(KeywordAbility keyword) {
        return switch (keyword) {
            case KeywordAbility.Simple simple -> Labels.word(simple);
            case KeywordAbility.Enchant _ -> "enchant";
            case KeywordAbility.Landwalk(ObjectFilter.OfSubtype(LandType land)) -> Labels.word(land) + "walk";
            case KeywordAbility.Landwalk _ -> "landwalk";
            case KeywordAbility.Protection(ObjectFilter.OfColor(var color)) -> "protection from " + Labels.word(color);
            case KeywordAbility.Protection(ObjectFilter.OfType(var type)) ->
                "protection from " + Labels.word(type) + "s";
            case KeywordAbility.Protection _ -> "protection";
        };
    }
}
