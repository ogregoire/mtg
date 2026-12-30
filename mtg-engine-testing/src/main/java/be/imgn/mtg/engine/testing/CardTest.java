package be.imgn.mtg.engine.testing;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * A test of one or more cards. Its first parameter is the {@link Scenario}.
 *
 * <p>With several cards, the test runs once for each of them. Other parameters then receive the name of the card and
 * the other columns of the {@link #table}.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@TestTemplate
@Tag("card")
@ExtendWith(CardTestExtension.class)
public @interface CardTest {
    /**
     * Returns the cards being tested.
     *
     * @return their full names
     */
    String[] value() default {};

    /**
     * Returns a table for cards that differ only in their values: a line for each card, with columns between {@code |}.
     * The first column is the name.
     *
     * @return the table, or an empty text
     */
    String table() default "";
}
