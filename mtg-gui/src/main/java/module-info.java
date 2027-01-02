/** The window of a player: boosters to get and to open, and the inventory. */
module be.imgn.mtg.gui {
    requires be.imgn.gaia.core;
    requires transitive be.imgn.mtg.carddata;
    requires transitive be.imgn.mtg.collection;
    requires transitive be.imgn.mtg.products;
    requires javafx.base;
    requires javafx.controls;
    requires javafx.graphics;
    requires static org.jspecify;

    exports be.imgn.mtg.gui;
}
