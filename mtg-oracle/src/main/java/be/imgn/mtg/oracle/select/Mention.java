package be.imgn.mtg.oracle.select;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Target;

/**
 * Something that instructions name once and then refer to as {@link Selection.Subject}: targets to choose, or objects
 * and players that later words call "it", "they" or "that player".
 */
@Rule({"115.1", "608.2c"})
public sealed interface Mention permits Target, Selection {}
