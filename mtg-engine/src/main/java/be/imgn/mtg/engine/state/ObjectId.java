package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;

/**
 * Identifies an object. A card that changes zones becomes a new object, with a new identifier.
 *
 * @param value the number of the object, which also tells the order in which the objects came to exist
 */
@Rule("400.7")
public record ObjectId(int value) implements Subject {}
