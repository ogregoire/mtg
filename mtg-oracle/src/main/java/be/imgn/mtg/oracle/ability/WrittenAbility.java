package be.imgn.mtg.oracle.ability;

import be.imgn.mtg.annotations.Rule;

/**
 * An ability as a card or an effect writes it: in full, or as a keyword, which stands for one or more abilities. An
 * object gains and loses what is written, while the game uses what it stands for.
 */
@Rule({"113.1a", "702.1"})
public sealed interface WrittenAbility permits Ability, KeywordAbility {}
