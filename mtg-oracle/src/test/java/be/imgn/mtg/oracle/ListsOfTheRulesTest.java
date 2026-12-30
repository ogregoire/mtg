package be.imgn.mtg.oracle;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.type.ArtifactType;
import be.imgn.mtg.oracle.type.BattleType;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.DungeonType;
import be.imgn.mtg.oracle.type.EnchantmentType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.PlanarType;
import be.imgn.mtg.oracle.type.PlaneswalkerType;
import be.imgn.mtg.oracle.type.SpellType;
import be.imgn.mtg.oracle.type.Supertype;
import be.imgn.mtg.rules.ComprehensiveRules;
import be.imgn.mtg.rules.RulesLibrary;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Compares the values that the model takes from the rules with the latest rules. */
@Tag("repo")
class ListsOfTheRulesTest {
    private static final ComprehensiveRules RULES =
            new RulesLibrary(Path.of("..", "docs", "rules").toAbsolutePath()).latest();

    @Test
    @Rule({"205.2a", "205.4a"})
    void cardTypesAndSupertypes() {
        assertThat(names(CardType.values())).containsExactlyInAnyOrder(listed("205.2a", "The card types are "));
        assertThat(names(Supertype.values())).containsExactlyInAnyOrder(listed("205.4a", "The supertypes are "));
    }

    @Test
    @Rule({"205.3g", "205.3h", "205.3i", "205.3j", "205.3k", "205.3m", "205.3n", "205.3p", "205.3q"})
    void subtypes() {
        assertThat(names(ArtifactType.values())).containsExactlyInAnyOrder(listed("205.3g", "The artifact types are "));
        assertThat(names(EnchantmentType.values()))
                .containsExactlyInAnyOrder(listed("205.3h", "The enchantment types are "));
        assertThat(names(LandType.values())).containsExactlyInAnyOrder(listed("205.3i", "The land types are "));
        assertThat(names(PlaneswalkerType.values()))
                .containsExactlyInAnyOrder(listed("205.3j", "The planeswalker types are "));
        assertThat(names(SpellType.values())).containsExactlyInAnyOrder(listed("205.3k", "The spell types are "));
        assertThat(names(CreatureType.values()))
                .contains(listed("205.3m", "One creature type is two words long: "))
                .contains(listed("205.3m", "All other creature types are one word long: "))
                .hasSize(listed("205.3m", "All other creature types are one word long: ").length + 1);
        assertThat(names(PlanarType.values())).containsExactlyInAnyOrder(listed("205.3n", "The planar types are "));
        assertThat(names(DungeonType.values())).containsExactly(listed("205.3p", "That dungeon type is "));
        assertThat(names(BattleType.values())).containsExactly(listed("205.3q", "That battle type is "));
    }

    private static String[] names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toArray(String[]::new);
    }

    /** Returns the names of the constants for the list that follows an introduction, up to the end of the sentence. */
    private static String[] listed(String rule, String introduction) {
        var text = RULES.rule(rule).orElseThrow().text();
        var start = text.indexOf(introduction);
        assertThat(start).as("\"%s\" in rule %s", introduction, rule).isNotNegative();
        var list = text.substring(start + introduction.length())
                .replaceAll(" \\(see rule [^)]*\\)", "")
                .split("\\.(?: |$)", 2)[0];
        return Arrays.stream(list.split(","))
                .map(item -> constant(item.strip().replaceFirst("^and ", "")))
                .toArray(String[]::new);
    }

    private static String constant(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("[\\p{M}'’]", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_");
    }
}
