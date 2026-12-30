/** Turns card data into the model. */
// dot-parse, which is mandatory, and the library it depends on have no module descriptor.
@SuppressWarnings("requires-automatic")
module be.imgn.mtg.parser {
    requires be.imgn.gaia.core;
    requires be.imgn.mtg.annotations;
    requires transitive be.imgn.mtg.carddata;
    requires transitive be.imgn.mtg.oracle;
    requires com.google.common.labs.parse;
    requires com.google.mu;
    requires static org.jspecify;

    exports be.imgn.mtg.parser;
}
