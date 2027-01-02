/** The print sheets of the sets, and the boosters that are cut from them. */
module be.imgn.mtg.products {
    requires transitive be.imgn.gaia.core;
    requires transitive be.imgn.mtg.carddata;
    requires be.imgn.toml;
    requires static org.jspecify;

    exports be.imgn.mtg.products;
}
