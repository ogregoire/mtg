package be.imgn.mtg.gui;

/**
 * A kind of booster that a player can get.
 *
 * @param code the code that names it, in lower case
 * @param name the name shown to the player
 */
public record Product(String code, String name) {}
