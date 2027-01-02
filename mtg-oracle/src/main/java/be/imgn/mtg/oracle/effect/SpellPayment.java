package be.imgn.mtg.oracle.effect;

import be.imgn.mtg.annotations.Rule;

/** What a player pays for a spell that an effect lets the player cast. */
@Rule("118.9")
public enum SpellPayment {
    /** Its costs, as for any spell. */
    @Rule("601.2f")
    ITS_COSTS,
    /** Nothing for its mana cost, as in "without paying its mana cost". Its additional costs are still paid. */
    @Rule({"118.9", "118.9d"})
    WITHOUT_MANA_COST
}
