package be.imgn.mtg.rules;

/** A made-up document with the structure of the Comprehensive Rules. */
final class SampleRules {
    static final String TEXT = """
            \uFEFFMagic: The Gathering Comprehensive Rules

            These rules are effective as of November 6, 2026.

            Contents

            1. Game Concepts
            100. General

            Glossary

            Credits

            1. Game Concepts

            100. General

            100.1. These rules apply to “any” game.

            100.1a A subrule.
            Example: It’s an example.

            100.10. Not a subrule of 100.1.

            101. The Magic Golden Rules

            101.1. The card wins.
                 Another paragraph.

            Glossary

            Abandon
            To turn a scheme face down.
            See rule 100.1.

            Ability Word
            No rules meaning.

            \s
            Credits

            Somebody
            """.replace("\n", "\r\n");

    private SampleRules() {}
}
