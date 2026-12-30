package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The planar types. */
@Rule("205.3n")
public enum PlanarType implements Subtype {
    /** The Abyss. */
    THE_ABYSS,
    /** Alara. */
    ALARA,
    /** Alfava Metraxis. */
    ALFAVA_METRAXIS,
    /** Amonkhet. */
    AMONKHET,
    /** Androzani Minor. */
    ANDROZANI_MINOR,
    /** Antausia. */
    ANTAUSIA,
    /** Apalapucia. */
    APALAPUCIA,
    /** Arcavios. */
    ARCAVIOS,
    /** Arkhos. */
    ARKHOS,
    /** Avishkar. */
    AVISHKAR,
    /** Azgol. */
    AZGOL,
    /** Belenon. */
    BELENON,
    /** Bolas's Meditation Realm. */
    BOLASS_MEDITATION_REALM,
    /** Capenna. */
    CAPENNA,
    /** Cridhe. */
    CRIDHE,
    /** The Dalek Asylum. */
    THE_DALEK_ASYLUM,
    /** Darillium. */
    DARILLIUM,
    /** Dominaria. */
    DOMINARIA,
    /** Earth. */
    EARTH,
    /** Echoir. */
    ECHOIR,
    /** Eldraine. */
    ELDRAINE,
    /** Equilor. */
    EQUILOR,
    /** Ergamon. */
    ERGAMON,
    /** Fabacin. */
    FABACIN,
    /** Fiora. */
    FIORA,
    /** Gallifrey. */
    GALLIFREY,
    /** Gargantikar. */
    GARGANTIKAR,
    /** Gobakhan. */
    GOBAKHAN,
    /** Horsehead Nebula. */
    HORSEHEAD_NEBULA,
    /** Ikoria. */
    IKORIA,
    /** Innistrad. */
    INNISTRAD,
    /** Iquatana. */
    IQUATANA,
    /** Ir. */
    IR,
    /** Ixalan. */
    IXALAN,
    /** Kaldheim. */
    KALDHEIM,
    /** Kamigawa. */
    KAMIGAWA,
    /** Kandoka. */
    KANDOKA,
    /** Karsus. */
    KARSUS,
    /** Kephalai. */
    KEPHALAI,
    /** Kinshala. */
    KINSHALA,
    /** Kolbahan. */
    KOLBAHAN,
    /** Kylem. */
    KYLEM,
    /** Kyneth. */
    KYNETH,
    /** The Library. */
    THE_LIBRARY,
    /** Lorwyn. */
    LORWYN,
    /** Luvion. */
    LUVION,
    /** Mars. */
    MARS,
    /** Mercadia. */
    MERCADIA,
    /** Mirrodin. */
    MIRRODIN,
    /** Moag. */
    MOAG,
    /** Mongseng. */
    MONGSENG,
    /** Moon. */
    MOON,
    /** Muraganda. */
    MURAGANDA,
    /** Necros. */
    NECROS,
    /** New Earth. */
    NEW_EARTH,
    /** New Phyrexia. */
    NEW_PHYREXIA,
    /** Outside Mutter's Spiral. */
    OUTSIDE_MUTTERS_SPIRAL,
    /** Phyrexia. */
    PHYREXIA,
    /** Pyrulea. */
    PYRULEA,
    /** Rabiah. */
    RABIAH,
    /** Rath. */
    RATH,
    /** Ravnica. */
    RAVNICA,
    /** Regatha. */
    REGATHA,
    /** Segovia. */
    SEGOVIA,
    /** Serra's Realm. */
    SERRAS_REALM,
    /** Shadowmoor. */
    SHADOWMOOR,
    /** Shandalar. */
    SHANDALAR,
    /** Shenmeng. */
    SHENMENG,
    /** Skaro. */
    SKARO,
    /** Spacecraft. */
    SPACECRAFT,
    /** Tarkir. */
    TARKIR,
    /** Theros. */
    THEROS,
    /** Time. */
    TIME,
    /** Trenzalore. */
    TRENZALORE,
    /** Ulgrotha. */
    ULGROTHA,
    /** Unknown Planet. */
    UNKNOWN_PLANET,
    /** Valla. */
    VALLA,
    /** Vryn. */
    VRYN,
    /** Wildfire. */
    WILDFIRE,
    /** Xerex. */
    XEREX,
    /** Zendikar. */
    ZENDIKAR,
    /** Zhalfir. */
    ZHALFIR;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.PLANE);
    }
}
