package be.imgn.mtg.oracle.ability;

import be.imgn.mtg.annotations.Rule;

/**
 * An ability as a card or an effect writes it: in full, as a keyword, which stands for one or more abilities, or as a
 * cost that the text of a spell adds. An object gains and loses what is written, while the game uses what it stands
 * for.
 */
@Rule({"113.1a", "118.8", "702.1"})
public sealed interface WrittenAbility permits Ability, KeywordAbility, AdditionalCost {}
