/** The commands of {@code ./mtg}. */
module be.imgn.mtg.cli {
    requires be.imgn.gaia.core;
    requires be.imgn.inject;
    requires be.imgn.mtg.carddata;
    requires be.imgn.mtg.collection;
    requires be.imgn.mtg.db;
    requires be.imgn.mtg.fixtures;
    requires be.imgn.mtg.gui;
    requires be.imgn.mtg.parser;
    requires be.imgn.mtg.products;
    requires be.imgn.mtg.rules;
    requires be.imgn.toml;
    requires java.net.http;
    requires java.sql;
    requires static org.jspecify;
}
