package be.imgn.mtg.collection;

/**
 * A booster that a player owns and has not opened. Its cards are not decided yet: they are when it is opened.
 *
 * @param id the number that identifies it among all boosters
 * @param product the code of the kind of booster
 */
public record UnopenedBooster(long id, String product) {}
