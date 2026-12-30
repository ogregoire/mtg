package be.imgn.mtg.db;

import java.time.LocalDate;

/**
 * A set of cards.
 *
 * @param code the code, in lower case
 * @param name the name
 * @param type the kind of set, in the words of Scryfall
 * @param releasedAt when its first card was or will be released
 * @param cards how many different cards it contains
 */
public record CardSet(String code, String name, String type, LocalDate releasedAt, int cards) {}
