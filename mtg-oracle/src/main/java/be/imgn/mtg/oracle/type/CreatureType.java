package be.imgn.mtg.oracle.type;

import be.imgn.mtg.annotations.Rule;
import java.util.Set;

/** The creature types. */
@Rule("205.3m")
public enum CreatureType implements Subtype {
    /** Advisor. */
    ADVISOR,
    /** Aenar. */
    AENAR,
    /** Aetherborn. */
    AETHERBORN,
    /** Alien. */
    ALIEN,
    /** Ally. */
    ALLY,
    /** Andorian. */
    ANDORIAN,
    /** Android. */
    ANDROID,
    /** Angel. */
    ANGEL,
    /** Antelope. */
    ANTELOPE,
    /** Ape. */
    APE,
    /** Archer. */
    ARCHER,
    /** Archon. */
    ARCHON,
    /** Armadillo. */
    ARMADILLO,
    /** Army. */
    ARMY,
    /** Artificer. */
    ARTIFICER,
    /** Assassin. */
    ASSASSIN,
    /** Assembly-Worker. */
    ASSEMBLY_WORKER,
    /** Astartes. */
    ASTARTES,
    /** Atog. */
    ATOG,
    /** Aurochs. */
    AUROCHS,
    /** Avatar. */
    AVATAR,
    /** Azra. */
    AZRA,
    /** Badger. */
    BADGER,
    /** Bajoran. */
    BAJORAN,
    /** Balloon. */
    BALLOON,
    /** Barbarian. */
    BARBARIAN,
    /** Bard. */
    BARD,
    /** Basilisk. */
    BASILISK,
    /** Bat. */
    BAT,
    /** Bear. */
    BEAR,
    /** Beast. */
    BEAST,
    /** Beaver. */
    BEAVER,
    /** Beeble. */
    BEEBLE,
    /** Beholder. */
    BEHOLDER,
    /** Berserker. */
    BERSERKER,
    /** Betazoid. */
    BETAZOID,
    /** Bird. */
    BIRD,
    /** Bison. */
    BISON,
    /** Blinkmoth. */
    BLINKMOTH,
    /** Boar. */
    BOAR,
    /** Bolian. */
    BOLIAN,
    /** Borg. */
    BORG,
    /** Brikar. */
    BRIKAR,
    /** Bringer. */
    BRINGER,
    /** Brushwagg. */
    BRUSHWAGG,
    /** Caitian. */
    CAITIAN,
    /** Camarid. */
    CAMARID,
    /** Camel. */
    CAMEL,
    /** Capybara. */
    CAPYBARA,
    /** Cardassian. */
    CARDASSIAN,
    /** Caribou. */
    CARIBOU,
    /** Carrier. */
    CARRIER,
    /** Cat. */
    CAT,
    /** Centaur. */
    CENTAUR,
    /** Child. */
    CHILD,
    /** Chimera. */
    CHIMERA,
    /** Citizen. */
    CITIZEN,
    /** Cleric. */
    CLERIC,
    /** Clown. */
    CLOWN,
    /** Cockatrice. */
    COCKATRICE,
    /** Construct. */
    CONSTRUCT,
    /** Coward. */
    COWARD,
    /** Coyote. */
    COYOTE,
    /** Crab. */
    CRAB,
    /** Crocodile. */
    CROCODILE,
    /** Custodes. */
    CUSTODES,
    /** Cyberman. */
    CYBERMAN,
    /** Cyclops. */
    CYCLOPS,
    /** C'tan. */
    CTAN,
    /** Dalek. */
    DALEK,
    /** Dauthi. */
    DAUTHI,
    /** Demigod. */
    DEMIGOD,
    /** Demon. */
    DEMON,
    /** Denobulan. */
    DENOBULAN,
    /** Deserter. */
    DESERTER,
    /** Detective. */
    DETECTIVE,
    /** Devil. */
    DEVIL,
    /** Dinosaur. */
    DINOSAUR,
    /** Djinn. */
    DJINN,
    /** Doctor. */
    DOCTOR,
    /** Dog. */
    DOG,
    /** Dragon. */
    DRAGON,
    /** Drake. */
    DRAKE,
    /** Dreadnought. */
    DREADNOUGHT,
    /** Drix. */
    DRIX,
    /** Drone. */
    DRONE,
    /** Druid. */
    DRUID,
    /** Dryad. */
    DRYAD,
    /** Dwarf. */
    DWARF,
    /** Echidna. */
    ECHIDNA,
    /** Edosian. */
    EDOSIAN,
    /** Efreet. */
    EFREET,
    /** Egg. */
    EGG,
    /** El-Aurian. */
    EL_AURIAN,
    /** Elder. */
    ELDER,
    /** Eldrazi. */
    ELDRAZI,
    /** Elemental. */
    ELEMENTAL,
    /** Elephant. */
    ELEPHANT,
    /** Elf. */
    ELF,
    /** Elk. */
    ELK,
    /** Employee. */
    EMPLOYEE,
    /** Eternal. */
    ETERNAL,
    /** Excalbian. */
    EXCALBIAN,
    /** Eye. */
    EYE,
    /** Faerie. */
    FAERIE,
    /** Ferengi. */
    FERENGI,
    /** Ferret. */
    FERRET,
    /** Fish. */
    FISH,
    /** Flagbearer. */
    FLAGBEARER,
    /** Fox. */
    FOX,
    /** Fractal. */
    FRACTAL,
    /** Frog. */
    FROG,
    /** Fungus. */
    FUNGUS,
    /** Gamer. */
    GAMER,
    /** Gamma. */
    GAMMA,
    /** Gargoyle. */
    GARGOYLE,
    /** Germ. */
    GERM,
    /** Giant. */
    GIANT,
    /** Giraffe. */
    GIRAFFE,
    /** Gith. */
    GITH,
    /** Glimmer. */
    GLIMMER,
    /** Gnoll. */
    GNOLL,
    /** Gnome. */
    GNOME,
    /** Goat. */
    GOAT,
    /** Goblin. */
    GOBLIN,
    /** God. */
    GOD,
    /** Golem. */
    GOLEM,
    /** Gorgon. */
    GORGON,
    /** Gorn. */
    GORN,
    /** Graveborn. */
    GRAVEBORN,
    /** Gremlin. */
    GREMLIN,
    /** Griffin. */
    GRIFFIN,
    /** Guest. */
    GUEST,
    /** Hag. */
    HAG,
    /** Halfling. */
    HALFLING,
    /** Hamster. */
    HAMSTER,
    /** Harpy. */
    HARPY,
    /** Hedgehog. */
    HEDGEHOG,
    /** Hellion. */
    HELLION,
    /** Hero. */
    HERO,
    /** Hippo. */
    HIPPO,
    /** Hippogriff. */
    HIPPOGRIFF,
    /** Hirogen. */
    HIROGEN,
    /** Homarid. */
    HOMARID,
    /** Homunculus. */
    HOMUNCULUS,
    /** Horror. */
    HORROR,
    /** Horse. */
    HORSE,
    /** Human. */
    HUMAN,
    /** Hydra. */
    HYDRA,
    /** Hyena. */
    HYENA,
    /** Illusion. */
    ILLUSION,
    /** Illyrian. */
    ILLYRIAN,
    /** Imp. */
    IMP,
    /** Incarnation. */
    INCARNATION,
    /** Inhuman. */
    INHUMAN,
    /** Inkling. */
    INKLING,
    /** Inquisitor. */
    INQUISITOR,
    /** Insect. */
    INSECT,
    /** Jackal. */
    JACKAL,
    /** Jellyfish. */
    JELLYFISH,
    /** Jem'Hadar. */
    JEMHADAR,
    /** Juggernaut. */
    JUGGERNAUT,
    /** Kangaroo. */
    KANGAROO,
    /** Kavu. */
    KAVU,
    /** Kelpien. */
    KELPIEN,
    /** Kirin. */
    KIRIN,
    /** Kithkin. */
    KITHKIN,
    /** Klingon. */
    KLINGON,
    /** Knight. */
    KNIGHT,
    /** Kobold. */
    KOBOLD,
    /** Kor. */
    KOR,
    /** Kraken. */
    KRAKEN,
    /** Kree. */
    KREE,
    /** Kwejian. */
    KWEJIAN,
    /** Lamia. */
    LAMIA,
    /** Lammasu. */
    LAMMASU,
    /** Lanthanite. */
    LANTHANITE,
    /** Leech. */
    LEECH,
    /** Lemur. */
    LEMUR,
    /** Leviathan. */
    LEVIATHAN,
    /** Lhurgoyf. */
    LHURGOYF,
    /** Licid. */
    LICID,
    /** Lizard. */
    LIZARD,
    /** Llama. */
    LLAMA,
    /** Lobster. */
    LOBSTER,
    /** Manticore. */
    MANTICORE,
    /** Masticore. */
    MASTICORE,
    /** Medusan. */
    MEDUSAN,
    /** Melkotian. */
    MELKOTIAN,
    /** Mercenary. */
    MERCENARY,
    /** Merfolk. */
    MERFOLK,
    /** Metathran. */
    METATHRAN,
    /** Minion. */
    MINION,
    /** Minotaur. */
    MINOTAUR,
    /** Mite. */
    MITE,
    /** Mole. */
    MOLE,
    /** Monger. */
    MONGER,
    /** Mongoose. */
    MONGOOSE,
    /** Monk. */
    MONK,
    /** Monkey. */
    MONKEY,
    /** Moogle. */
    MOOGLE,
    /** Moonfolk. */
    MOONFOLK,
    /** Mount. */
    MOUNT,
    /** Mouse. */
    MOUSE,
    /** Mutant. */
    MUTANT,
    /** Myr. */
    MYR,
    /** Mystic. */
    MYSTIC,
    /** Nautilus. */
    NAUTILUS,
    /** Na'kuhl. */
    NAKUHL,
    /** Necron. */
    NECRON,
    /** Nephilim. */
    NEPHILIM,
    /** Nightmare. */
    NIGHTMARE,
    /** Nightstalker. */
    NIGHTSTALKER,
    /** Ninja. */
    NINJA,
    /** Noble. */
    NOBLE,
    /** Noggle. */
    NOGGLE,
    /** Nomad. */
    NOMAD,
    /** Nymph. */
    NYMPH,
    /** Ocampa. */
    OCAMPA,
    /** Octopus. */
    OCTOPUS,
    /** Officer. */
    OFFICER,
    /** Ogre. */
    OGRE,
    /** Ooze. */
    OOZE,
    /** Orb. */
    ORB,
    /** Orc. */
    ORC,
    /** Orgg. */
    ORGG,
    /** Orion. */
    ORION,
    /** Otter. */
    OTTER,
    /** Ouphe. */
    OUPHE,
    /** Ox. */
    OX,
    /** Oyster. */
    OYSTER,
    /** Pangolin. */
    PANGOLIN,
    /** Peasant. */
    PEASANT,
    /** Pegasus. */
    PEGASUS,
    /** Pentavite. */
    PENTAVITE,
    /** Performer. */
    PERFORMER,
    /** Pest. */
    PEST,
    /** Phelddagrif. */
    PHELDDAGRIF,
    /** Phoenix. */
    PHOENIX,
    /** Phyrexian. */
    PHYREXIAN,
    /** Pilot. */
    PILOT,
    /** Pincher. */
    PINCHER,
    /** Pirate. */
    PIRATE,
    /** Plant. */
    PLANT,
    /** Platypus. */
    PLATYPUS,
    /** Porcupine. */
    PORCUPINE,
    /** Possum. */
    POSSUM,
    /** Praetor. */
    PRAETOR,
    /** Primarch. */
    PRIMARCH,
    /** Prism. */
    PRISM,
    /** Processor. */
    PROCESSOR,
    /** Q. */
    Q,
    /** Qu. */
    QU,
    /** Rabbit. */
    RABBIT,
    /** Raccoon. */
    RACCOON,
    /** Ranger. */
    RANGER,
    /** Rat. */
    RAT,
    /** Rebel. */
    REBEL,
    /** Reflection. */
    REFLECTION,
    /** Rhino. */
    RHINO,
    /** Rigger. */
    RIGGER,
    /** Robot. */
    ROBOT,
    /** Rogue. */
    ROGUE,
    /** Romulan. */
    ROMULAN,
    /** Sable. */
    SABLE,
    /** Salamander. */
    SALAMANDER,
    /** Samurai. */
    SAMURAI,
    /** Sand. */
    SAND,
    /** Saproling. */
    SAPROLING,
    /** Satyr. */
    SATYR,
    /** Scarecrow. */
    SCARECROW,
    /** Scientist. */
    SCIENTIST,
    /** Scion. */
    SCION,
    /** Scorpion. */
    SCORPION,
    /** Scout. */
    SCOUT,
    /** Sculpture. */
    SCULPTURE,
    /** Seal. */
    SEAL,
    /** Serf. */
    SERF,
    /** Serpent. */
    SERPENT,
    /** Servo. */
    SERVO,
    /** Shade. */
    SHADE,
    /** Shaman. */
    SHAMAN,
    /** Shapeshifter. */
    SHAPESHIFTER,
    /** Shark. */
    SHARK,
    /** Sheep. */
    SHEEP,
    /** Shi'ar. */
    SHIAR,
    /** Siren. */
    SIREN,
    /** Skeleton. */
    SKELETON,
    /** Skrull. */
    SKRULL,
    /** Skunk. */
    SKUNK,
    /** Slith. */
    SLITH,
    /** Sliver. */
    SLIVER,
    /** Sloth. */
    SLOTH,
    /** Slug. */
    SLUG,
    /** Snail. */
    SNAIL,
    /** Snake. */
    SNAKE,
    /** Soldier. */
    SOLDIER,
    /** Soltari. */
    SOLTARI,
    /** Sorcerer. */
    SORCERER,
    /** Spawn. */
    SPAWN,
    /** Specter. */
    SPECTER,
    /** Spellshaper. */
    SPELLSHAPER,
    /** Sphinx. */
    SPHINX,
    /** Spider. */
    SPIDER,
    /** Spike. */
    SPIKE,
    /** Spirit. */
    SPIRIT,
    /** Splinter. */
    SPLINTER,
    /** Sponge. */
    SPONGE,
    /** Spy. */
    SPY,
    /** Squid. */
    SQUID,
    /** Squirrel. */
    SQUIRREL,
    /** Starfish. */
    STARFISH,
    /** Surrakar. */
    SURRAKAR,
    /** Survivor. */
    SURVIVOR,
    /** Symbiote. */
    SYMBIOTE,
    /** Synth. */
    SYNTH,
    /** Talaxian. */
    TALAXIAN,
    /** Talosian. */
    TALOSIAN,
    /** Tamarian. */
    TAMARIAN,
    /** Tellarite. */
    TELLARITE,
    /** Tentacle. */
    TENTACLE,
    /** Tetravite. */
    TETRAVITE,
    /** Thalakos. */
    THALAKOS,
    /** Tholian. */
    THOLIAN,
    /** Thopter. */
    THOPTER,
    /** Thrull. */
    THRULL,
    /** Tiefling. */
    TIEFLING,
    /** Time Lord. */
    TIME_LORD,
    /** Tosk. */
    TOSK,
    /** Toy. */
    TOY,
    /** Treefolk. */
    TREEFOLK,
    /** Tribble. */
    TRIBBLE,
    /** Trill. */
    TRILL,
    /** Trilobite. */
    TRILOBITE,
    /** Triskelavite. */
    TRISKELAVITE,
    /** Troll. */
    TROLL,
    /** Turtle. */
    TURTLE,
    /** Tyranid. */
    TYRANID,
    /** Unicorn. */
    UNICORN,
    /** Utrom. */
    UTROM,
    /** Vampire. */
    VAMPIRE,
    /** Varmint. */
    VARMINT,
    /** Vau-N'Akat. */
    VAU_NAKAT,
    /** Vedalken. */
    VEDALKEN,
    /** Villain. */
    VILLAIN,
    /** Volver. */
    VOLVER,
    /** Vorta. */
    VORTA,
    /** Vulcan. */
    VULCAN,
    /** Wall. */
    WALL,
    /** Walrus. */
    WALRUS,
    /** Warlock. */
    WARLOCK,
    /** Warrior. */
    WARRIOR,
    /** Weasel. */
    WEASEL,
    /** Weird. */
    WEIRD,
    /** Werewolf. */
    WEREWOLF,
    /** Whale. */
    WHALE,
    /** Wizard. */
    WIZARD,
    /** Wolf. */
    WOLF,
    /** Wolverine. */
    WOLVERINE,
    /** Wombat. */
    WOMBAT,
    /** Worm. */
    WORM,
    /** Wraith. */
    WRAITH,
    /** Wurm. */
    WURM,
    /** Xindi. */
    XINDI,
    /** Yeti. */
    YETI,
    /** Zombie. */
    ZOMBIE,
    /** Zubera. */
    ZUBERA;

    @Override
    public Set<CardType> cardTypes() {
        return Set.of(CardType.CREATURE, CardType.KINDRED);
    }
}
