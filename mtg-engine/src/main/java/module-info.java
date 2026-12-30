/** Plays the game by the Comprehensive Rules. */
module be.imgn.mtg.engine {
    requires be.imgn.gaia.core;
    requires transitive be.imgn.inject;
    requires transitive be.imgn.mtg.annotations;
    requires transitive be.imgn.mtg.oracle;
    requires static org.jspecify;

    exports be.imgn.mtg.engine.layer;
    exports be.imgn.mtg.engine.game;
    exports be.imgn.mtg.engine.query;
    exports be.imgn.mtg.engine.state;
    exports be.imgn.mtg.engine.support;
}
