package be.imgn.mtg.db;

import java.time.LocalDate;

/**
 * A ruling about a card. Rulings explain the rules, but are not a source of law.
 *
 * @param publishedAt when it was published
 * @param comment the text
 */
public record Ruling(LocalDate publishedAt, String comment) {}
