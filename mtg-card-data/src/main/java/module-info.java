import be.imgn.json.spi.JsonBinder;
import be.imgn.mtg.carddata.$CardData$$JsonBinder;
import be.imgn.mtg.carddata.$PrintData$$JsonBinder;

/** Plain card data, as the database stores it and the parser reads it. */
module be.imgn.mtg.carddata {
    requires be.imgn.gaia.core;
    requires transitive be.imgn.json;
    requires static transitive org.jspecify;

    exports be.imgn.mtg.carddata;

    provides JsonBinder with
            $CardData$$JsonBinder,
            $PrintData$$JsonBinder;
}
