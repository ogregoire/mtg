package be.imgn.mtg.rules;

import java.nio.file.Path;

/**
 * A place in the project that cites a rule.
 *
 * @param number the number of the rule, such as {@code 704.5a}
 * @param file the file, relative to the root of the project
 * @param line the line, from 1
 */
public record Citation(String number, Path file, int line) {
    @Override
    public String toString() {
        return file + ":" + line;
    }
}
