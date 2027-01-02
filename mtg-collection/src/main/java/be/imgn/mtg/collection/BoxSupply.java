package be.imgn.mtg.collection;

/**
 * The display box that the boosters of a product are taken from, for all players.
 *
 * @param product the code of the kind of booster
 * @param box the number that identifies the box among all boxes
 * @param packs how many packs the box held when it was started
 * @param left how many of them nobody has taken yet; when none is left, the next booster starts a new box
 */
public record BoxSupply(String product, long box, int packs, int left) {}
