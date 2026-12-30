package be.imgn.mtg.engine.state;

import be.imgn.mtg.annotations.Rule;

/**
 * The counters of one kind on an object.
 *
 * @param count how many there are
 * @param timestamp when the last one was put there
 */
@Rule("613.7c")
public record Counters(int count, long timestamp) {}
