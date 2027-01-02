package be.imgn.mtg.engine.game;

import be.imgn.mtg.annotations.Rule;

/** What a player is asked to decide. */
public enum Question {
    /** Whether to take a mulligan. */
    @Rule("103.5")
    MULLIGAN,
    /** Which cards go on the bottom of the library after a mulligan, in what order. */
    @Rule("103.5")
    BOTTOM_OF_LIBRARY,
    /** Which modes of a spell or ability to use. */
    @Rule("601.2b")
    MODES,
    /** The value of X. */
    @Rule("601.2b")
    X,
    /** The targets for one use of the word "target". */
    @Rule("601.2c")
    TARGETS,
    /** Which mana ability to activate next while paying a cost, if any. */
    @Rule("601.2g")
    MANA_ABILITY,
    /** Which mana to spend. */
    @Rule("601.2h")
    MANA,
    /** Which of several costs to pay. */
    @Rule("601.2b")
    COST,
    /** In what order to pay the parts of a cost. */
    @Rule("601.2h")
    COST_ORDER,
    /** Which type of mana to add. */
    @Rule("106.4")
    MANA_TYPE,
    /** What to sacrifice. */
    @Rule("701.21a")
    SACRIFICE,
    /** What to discard. */
    @Rule("701.9b")
    DISCARD,
    /** Which objects an effect affects. */
    @Rule("608.2d")
    OBJECTS,
    /** Whether to do what an effect allows. */
    @Rule("608.2d")
    MAY,
    /** Which color. */
    @Rule("105.4")
    COLOR,
    /** Which creature type. */
    @Rule("205.3m")
    CREATURE_TYPE,
    /** Which word an effect replaces in a text, and by which other word. */
    @Rule("612.2")
    WORD,
    /** Which source of damage. */
    @Rule("609.7a")
    SOURCE,
    /** What to tap to pay a cost. */
    @Rule("701.26a")
    TAP,
    /** From what to remove counters to pay a cost. */
    @Rule("118.3")
    REMOVE_COUNTERS,
    /** Which kind of counter to remove, when the cost names no kind. */
    @Rule("122.1")
    COUNTER_KIND,
    /** Whether a creature assigns its combat damage as though it weren't blocked. */
    @Rule("510.1b")
    ASSIGN_AS_UNBLOCKED,
    /** Which of the possible effects happens. */
    @Rule("608.2d")
    OPTION,
    /** Which cards to find in a library. */
    @Rule("701.23a")
    SEARCH,
    /** Whether to pay a cost to avoid an effect. */
    @Rule("118.12a")
    PAY,
    /** In what order triggered abilities go on the stack, from the first to the last. */
    @Rule("603.3b")
    TRIGGER_ORDER,
    /** Which event makes a delayed ability trigger. */
    @Rule("603.7b")
    TRIGGER_EVENT,
    /** Which replacement or prevention effect applies next. */
    @Rule("616.1")
    REPLACEMENT,
    /** From which damage a shield protects first. */
    @Rule("615.7")
    DAMAGE_ORDER,
    /** In what order objects that move together get their timestamps or their place in a library or graveyard. */
    @Rule({"613.7m", "401.4", "404.3"})
    OBJECT_ORDER,
    /** What an Aura that was not cast enchants. */
    @Rule("303.4f")
    ENCHANT,
    /** Which legendary permanent to keep. */
    @Rule("704.5j")
    LEGEND,
    /** Which side of a coin comes up, called before the flip. */
    @Rule("705.2")
    COIN_CALL,
    /** Which of the coins that a player flipped have no result. */
    @Rule("705.3")
    IGNORED_COINS,
    /** Whether to stop a process that is repeated until the player chooses to stop. */
    @Rule("608.2d")
    STOP,
    /** Whether what an effect makes the player guess is true. */
    @Rule("608.2d")
    GUESS,
    /** Which step or phase, among those that an effect names. */
    @Rule("608.2d")
    STEP_OR_PHASE,
    /** Which player, when an effect lets a player choose one. */
    @Rule("608.2d")
    PLAYER
}
