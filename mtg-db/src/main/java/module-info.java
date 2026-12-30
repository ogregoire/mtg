import be.imgn.json.spi.JsonBinder;
import be.imgn.mtg.db.json.$BulkList$$JsonBinder;
import be.imgn.mtg.db.json.$ScryfallCard$$JsonBinder;
import be.imgn.mtg.db.json.$ScryfallRuling$$JsonBinder;
import be.imgn.mtg.db.json.$SyncState$$JsonBinder;

/** Downloads the card data of Scryfall into a local database, and reads it. */
module be.imgn.mtg.db {
    requires be.imgn.gaia.core;
    requires be.imgn.json;
    requires transitive be.imgn.mtg.carddata;
    requires transitive java.sql;
    requires static org.jspecify;
    // The driver of the database.
    requires org.xerial.sqlitejdbc;

    exports be.imgn.mtg.db;

    provides JsonBinder with
            $BulkList$$JsonBinder,
            $ScryfallCard$$JsonBinder,
            $ScryfallRuling$$JsonBinder,
            $SyncState$$JsonBinder;
}
