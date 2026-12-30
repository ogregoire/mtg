/** Tests cards in the engine. */
module be.imgn.mtg.engine.testing {
    requires be.imgn.gaia.core;
    requires transitive be.imgn.mtg.annotations;
    requires be.imgn.mtg.engine;
    requires be.imgn.mtg.fixtures;
    requires be.imgn.mtg.oracle;
    requires be.imgn.mtg.parser;
    requires transitive org.assertj.core;
    requires transitive org.junit.jupiter.api;
    requires static org.jspecify;

    exports be.imgn.mtg.engine.testing;
}
