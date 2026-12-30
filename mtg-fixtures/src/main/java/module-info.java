/** The card data that tests use, generated from the database. */
module be.imgn.mtg.fixtures {
    requires be.imgn.gaia.core;
    requires be.imgn.json;
    requires transitive be.imgn.mtg.carddata;
    requires static org.jspecify;

    exports be.imgn.mtg.fixtures;
}
