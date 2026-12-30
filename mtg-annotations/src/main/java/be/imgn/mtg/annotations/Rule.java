package be.imgn.mtg.annotations;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Cites the rules of the Comprehensive Rules that an element implements or verifies, down to the subrule, such as
 * {@code @Rule("704.5a")} or {@code @Rule({"601.2a", "601.2b"})}.
 *
 * <p>Every cited rule must exist in the latest version in {@code docs/rules}, and its text must support exactly what
 * the element does.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({
    ElementType.TYPE,
    ElementType.METHOD,
    ElementType.CONSTRUCTOR,
    ElementType.FIELD,
    ElementType.RECORD_COMPONENT,
    ElementType.PACKAGE
})
public @interface Rule {
    /**
     * Returns the numbers of the cited rules.
     *
     * @return rule numbers such as {@code 704.5a}, without a final period
     */
    String[] value();
}
