package be.imgn.mtg.engine.state;

/**
 * Identifies a player.
 *
 * @param value the number of the player
 */
public record PlayerId(int value) implements Subject {}
