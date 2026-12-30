package be.imgn.mtg.engine.testing;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Zone;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What a player has when a test begins. */
public final class PlayerSetup {
    @Rule("103.4")
    private static final int STARTING_LIFE = 20;

    private final Map<Zone, List<Placed>> cards = new EnumMap<>(Zone.class);
    private final Map<Reference, Reference> attachments = new LinkedHashMap<>();
    private final Map<Reference, Map<CounterKind, Integer>> counters = new LinkedHashMap<>();
    private int life = STARTING_LIFE;
    private Map<ManaType, Integer> mana = Map.of();

    PlayerSetup() {}

    /**
     * Puts cards into the hand.
     *
     * @param names the cards, as in "3 Forest", or "Forest#first" to give one a label
     * @return this
     */
    public PlayerSetup hand(String... names) {
        return put(Zone.HAND, false, names);
    }

    /**
     * Puts cards into the library, and nothing else. Without this, it contains twenty Plains.
     *
     * @param names the cards, from the top
     * @return this
     */
    public PlayerSetup library(String... names) {
        cards.putIfAbsent(Zone.LIBRARY, new ArrayList<>());
        return put(Zone.LIBRARY, false, names);
    }

    /**
     * Puts cards into the graveyard.
     *
     * @param names the cards, from the first one to the top
     * @return this
     */
    public PlayerSetup graveyard(String... names) {
        return put(Zone.GRAVEYARD, false, names);
    }

    /**
     * Puts cards into exile.
     *
     * @param names the cards
     * @return this
     */
    public PlayerSetup exile(String... names) {
        return put(Zone.EXILE, false, names);
    }

    /**
     * Puts untapped permanents onto the battlefield, which the player has controlled since before this turn.
     *
     * @param names the cards
     * @return this
     */
    public PlayerSetup battlefield(String... names) {
        return put(Zone.BATTLEFIELD, false, names);
    }

    /**
     * Puts tapped permanents onto the battlefield, which the player has controlled since before this turn.
     *
     * @param names the cards
     * @return this
     */
    public PlayerSetup tapped(String... names) {
        return put(Zone.BATTLEFIELD, true, names);
    }

    /**
     * Puts an Aura or Equipment onto the battlefield, attached to a permanent.
     *
     * @param name the Aura or Equipment
     * @param permanent the permanent, whoever controls it
     * @return this
     */
    public PlayerSetup attached(String name, String permanent) {
        attachments.put(Reference.parse(name), Reference.parse(permanent));
        return battlefield(name);
    }

    /**
     * Puts counters on a permanent.
     *
     * @param permanent the permanent, which must be on the battlefield
     * @param count how many counters
     * @param kind the kind of counter, as in "+1/+1" or "charge"
     * @return this
     */
    public PlayerSetup counters(String permanent, int count, String kind) {
        counters.computeIfAbsent(Reference.parse(permanent), _ -> new LinkedHashMap<>())
                .put(CounterNames.kind(kind), count);
        return this;
    }

    /**
     * Sets the life total, which is 20 without this.
     *
     * @param newLife the life total
     * @return this
     */
    public PlayerSetup life(int newLife) {
        life = newLife;
        return this;
    }

    /**
     * Puts mana into the mana pool, where it stays until the step or phase ends.
     *
     * @param symbols the mana, as in "{G}{G}"
     * @return this
     */
    @Rule("106.4")
    public PlayerSetup mana(String symbols) {
        mana = Labels.parseMana(symbols);
        return this;
    }

    private PlayerSetup put(Zone zone, boolean tapped, String... names) {
        Reference.parseAll(List.of(names))
                .forEach(card ->
                        cards.computeIfAbsent(zone, _ -> new ArrayList<>()).add(new Placed(card, tapped)));
        return this;
    }

    Map<Zone, List<Placed>> cards() {
        return cards;
    }

    Map<Reference, Reference> attachments() {
        return attachments;
    }

    Map<Reference, Map<CounterKind, Integer>> startingCounters() {
        return counters;
    }

    int startingLife() {
        return life;
    }

    Map<ManaType, Integer> startingMana() {
        return mana;
    }

    /** A card in its zone. */
    record Placed(Reference card, boolean tapped) {}
}
