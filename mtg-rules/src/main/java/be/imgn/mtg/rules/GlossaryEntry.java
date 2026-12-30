package be.imgn.mtg.rules;

/**
 * An entry of the glossary of the Comprehensive Rules.
 *
 * @param term the term, or the terms, it defines
 * @param definition the definition, on one or more lines
 */
public record GlossaryEntry(String term, String definition) {
    @Override
    public String toString() {
        return "Glossary: " + term + "\n" + definition;
    }
}
