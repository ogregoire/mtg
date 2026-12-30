package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The planeswalker types. */
@Rule("205.3j")
public enum PlaneswalkerType implements Subtype {
    /** Ajani. */
    AJANI,
    /** Aminatou. */
    AMINATOU,
    /** Angrath. */
    ANGRATH,
    /** Arlinn. */
    ARLINN,
    /** Arzakon. */
    ARZAKON,
    /** Ashiok. */
    ASHIOK,
    /** Bahamut. */
    BAHAMUT,
    /** Basri. */
    BASRI,
    /** Bolas. */
    BOLAS,
    /** Calix. */
    CALIX,
    /** Chandra. */
    CHANDRA,
    /** Comet. */
    COMET,
    /** Dack. */
    DACK,
    /** Dakkon. */
    DAKKON,
    /** Daretti. */
    DARETTI,
    /** Davriel. */
    DAVRIEL,
    /** Dellian. */
    DELLIAN,
    /** Dihada. */
    DIHADA,
    /** Domri. */
    DOMRI,
    /** Dovin. */
    DOVIN,
    /** Dyfed. */
    DYFED,
    /** Ellywick. */
    ELLYWICK,
    /** Elminster. */
    ELMINSTER,
    /** Elspeth. */
    ELSPETH,
    /** Estrid. */
    ESTRID,
    /** Feroz. */
    FEROZ,
    /** Freyalise. */
    FREYALISE,
    /** Garruk. */
    GARRUK,
    /** Gideon. */
    GIDEON,
    /** Greensleeves. */
    GREENSLEEVES,
    /** Grist. */
    GRIST,
    /** Guff. */
    GUFF,
    /** Huatli. */
    HUATLI,
    /** Jace. */
    JACE,
    /** Jared. */
    JARED,
    /** Jaya. */
    JAYA,
    /** Jeska. */
    JESKA,
    /** Kaito. */
    KAITO,
    /** Karn. */
    KARN,
    /** Kasmina. */
    KASMINA,
    /** Kaya. */
    KAYA,
    /** Kiora. */
    KIORA,
    /** Koth. */
    KOTH,
    /** Liliana. */
    LILIANA,
    /** Lolth. */
    LOLTH,
    /** Lukka. */
    LUKKA,
    /** Minsc. */
    MINSC,
    /** Mordenkainen. */
    MORDENKAINEN,
    /** Nahiri. */
    NAHIRI,
    /** Narset. */
    NARSET,
    /** Niko. */
    NIKO,
    /** Nissa. */
    NISSA,
    /** Nixilis. */
    NIXILIS,
    /** Oko. */
    OKO,
    /** Quintorius. */
    QUINTORIUS,
    /** Ral. */
    RAL,
    /** Rowan. */
    ROWAN,
    /** Saheeli. */
    SAHEELI,
    /** Samut. */
    SAMUT,
    /** Sarkhan. */
    SARKHAN,
    /** Serra. */
    SERRA,
    /** Sifa. */
    SIFA,
    /** Sivitri. */
    SIVITRI,
    /** Sorin. */
    SORIN,
    /** Szat. */
    SZAT,
    /** Tamiyo. */
    TAMIYO,
    /** Tasha. */
    TASHA,
    /** Teferi. */
    TEFERI,
    /** Teyo. */
    TEYO,
    /** Tezzeret. */
    TEZZERET,
    /** Thomil. */
    THOMIL,
    /** Tibalt. */
    TIBALT,
    /** Tyvar. */
    TYVAR,
    /** Ugin. */
    UGIN,
    /** Urza. */
    URZA,
    /** Venser. */
    VENSER,
    /** Vivien. */
    VIVIEN,
    /** Vraska. */
    VRASKA,
    /** Vronos. */
    VRONOS,
    /** Will. */
    WILL,
    /** Windgrace. */
    WINDGRACE,
    /** Worzel. */
    WORZEL,
    /** Wrenn. */
    WRENN,
    /** Xenagos. */
    XENAGOS,
    /** Yanggu. */
    YANGGU,
    /** Yanling. */
    YANLING,
    /** Zariel. */
    ZARIEL;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.PLANESWALKER);
    }
}
