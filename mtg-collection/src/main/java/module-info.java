/** What a player owns: unopened boosters, and the cards of an inventory. */
module be.imgn.mtg.collection {
    requires transitive be.imgn.gaia.core;
    requires transitive be.imgn.mtg.carddata;
    requires transitive be.imgn.mtg.products;
    requires java.sql;
    requires static org.jspecify;
    // The driver of the database.
    requires org.xerial.sqlitejdbc;

    exports be.imgn.mtg.collection;
}
