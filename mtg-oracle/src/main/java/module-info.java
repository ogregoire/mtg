/** The model of a card. */
module be.imgn.mtg.oracle {
    requires be.imgn.gaia.core;
    requires transitive be.imgn.mtg.annotations;
    requires static org.jspecify;

    exports be.imgn.mtg.oracle.ability;
    exports be.imgn.mtg.oracle.card;
    exports be.imgn.mtg.oracle.effect;
    exports be.imgn.mtg.oracle.event;
    exports be.imgn.mtg.oracle.mana;
    exports be.imgn.mtg.oracle.select;
    exports be.imgn.mtg.oracle.type;
    exports be.imgn.mtg.oracle.value;
}
