package be.imgn.mtg.engine.testing;

import org.assertj.core.api.AbstractAssert;
import org.assertj.core.api.Assertions;

/** Checks a permanent, spell or ability. */
public final class GameCardAssert extends AbstractAssert<GameCardAssert, GameCard> {
    private GameCardAssert(GameCard actual) {
        super(actual, GameCardAssert.class);
    }

    /**
     * Starts to check something.
     *
     * @param actual what to check
     * @return the checks
     */
    public static GameCardAssert assertThat(GameCard actual) {
        return new GameCardAssert(actual);
    }

    /**
     * Checks the power and toughness.
     *
     * @param power the power
     * @param toughness the toughness
     * @return this
     */
    public GameCardAssert hasPowerToughness(int power, int toughness) {
        isNotNull();
        Assertions.assertThat(actual.power()).as("%s of %s", "power", actual).contains(power);
        Assertions.assertThat(actual.toughness())
                .as("%s of %s", "toughness", actual)
                .contains(toughness);
        return this;
    }

    /**
     * Checks all colors.
     *
     * @param colors the colors, as in "green", or none for a colorless object
     * @return this
     */
    public GameCardAssert hasExactColors(String... colors) {
        isNotNull();
        Assertions.assertThat(actual.colors()).as("%s of %s", "colors", actual).containsExactlyInAnyOrder(colors);
        return this;
    }

    /**
     * Checks all supertypes, card types and subtypes.
     *
     * @param types the types, as in "creature" and "bear"
     * @return this
     */
    public GameCardAssert hasExactTypes(String... types) {
        isNotNull();
        Assertions.assertThat(actual.types()).as("%s of %s", "types", actual).containsExactlyInAnyOrder(types);
        return this;
    }

    /**
     * Checks that it has some keyword abilities.
     *
     * @param keywords the keywords, as in "flying", "islandwalk" or "protection from black"
     * @return this
     */
    public GameCardAssert has(String... keywords) {
        isNotNull();
        Assertions.assertThat(actual.keywords())
                .as("%s of %s", "keywords", actual)
                .contains(keywords);
        return this;
    }

    /**
     * Checks that it does not have some keyword abilities.
     *
     * @param keywords the keywords
     * @return this
     */
    public GameCardAssert doesNotHave(String... keywords) {
        isNotNull();
        Assertions.assertThat(actual.keywords())
                .as("%s of %s", "keywords", actual)
                .doesNotContain(keywords);
        return this;
    }

    /**
     * Checks how many abilities it has, with the mana ability of each basic land type.
     *
     * @param count how many
     * @return this
     */
    public GameCardAssert hasAbilities(int count) {
        isNotNull();
        Assertions.assertThat(actual.abilities())
                .as("%s of %s", "abilities", actual)
                .isEqualTo(count);
        return this;
    }

    /**
     * Checks that it has no abilities.
     *
     * @return this
     */
    public GameCardAssert hasNoAbilities() {
        isNotNull();
        Assertions.assertThat(actual.abilities())
                .as("%s of %s", "abilities", actual)
                .isZero();
        return this;
    }

    /**
     * Checks that it is tapped.
     *
     * @return this
     */
    public GameCardAssert isTapped() {
        isNotNull();
        Assertions.assertThat(actual.isTapped())
                .as("%s of %s", "tapped state", actual)
                .isTrue();
        return this;
    }

    /**
     * Checks that it is untapped.
     *
     * @return this
     */
    public GameCardAssert isUntapped() {
        isNotNull();
        Assertions.assertThat(actual.isTapped())
                .as("%s of %s", "tapped state", actual)
                .isFalse();
        return this;
    }

    /**
     * Checks the damage marked on it.
     *
     * @param damage the damage
     * @return this
     */
    public GameCardAssert hasDamage(int damage) {
        isNotNull();
        Assertions.assertThat(actual.damage()).as("%s of %s", "damage", actual).isEqualTo(damage);
        return this;
    }

    /**
     * Checks its counters of one kind.
     *
     * @param count how many
     * @param kind the kind, as in "+1/+1"
     * @return this
     */
    public GameCardAssert hasCounters(int count, String kind) {
        isNotNull();
        Assertions.assertThat(actual.counters(kind))
                .as("%s of %s", "counters", actual)
                .isEqualTo(count);
        return this;
    }

    /**
     * Checks its controller.
     *
     * @param player the controller
     * @return this
     */
    public GameCardAssert isControlledBy(Player player) {
        isNotNull();
        Assertions.assertThat(actual.controller())
                .as("%s of %s", "controller", actual)
                .isEqualTo(player);
        return this;
    }

    /**
     * Checks what it is attached to.
     *
     * @param name the permanent, with its label if it has one, or the player
     * @return this
     */
    public GameCardAssert isAttachedTo(String name) {
        isNotNull();
        Assertions.assertThat(actual.attachedTo())
                .as("%s of %s", "what it is attached to", actual)
                .contains(name);
        return this;
    }

    /**
     * Checks that it is attached to nothing.
     *
     * @return this
     */
    public GameCardAssert isNotAttached() {
        isNotNull();
        Assertions.assertThat(actual.attachedTo())
                .as("%s of %s", "what it is attached to", actual)
                .isEmpty();
        return this;
    }

    /**
     * Checks that it is attacking.
     *
     * @return this
     */
    public GameCardAssert isAttacking() {
        isNotNull();
        Assertions.assertThat(actual.isAttacking())
                .as("%s of %s", "attack", actual)
                .isTrue();
        return this;
    }

    /**
     * Checks that it is blocking.
     *
     * @return this
     */
    public GameCardAssert isBlocking() {
        isNotNull();
        Assertions.assertThat(actual.isBlocking())
                .as("%s of %s", "block", actual)
                .isTrue();
        return this;
    }

    /**
     * Checks that it is neither attacking nor blocking.
     *
     * @return this
     */
    public GameCardAssert isNotInCombat() {
        isNotNull();
        Assertions.assertThat(actual.isAttacking() || actual.isBlocking())
                .as("%s of %s", "combat", actual)
                .isFalse();
        return this;
    }
}
