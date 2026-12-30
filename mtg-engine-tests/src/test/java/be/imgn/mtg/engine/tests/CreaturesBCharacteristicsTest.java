package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** What is printed on the creatures: mana cost, power, toughness, color and types. */
class CreaturesBCharacteristicsTest {
    @CardTest(table = """
            Coral Eel               | {C}{U}                   | 2 | 1 | blue      | creature fish
            Eager Cadet             | {W}                      | 1 | 1 | white     | creature human soldier
            Fugitive Wizard         | {U}                      | 1 | 1 | blue      | creature human wizard
            Giant Octopus           | {C}{C}{C}{U}             | 3 | 3 | blue      | creature octopus
            Grizzly Bears           | {C}{G}                   | 2 | 2 | green     | creature bear
            Horned Turtle           | {C}{C}{U}                | 1 | 4 | blue      | creature turtle
            Norwood Ranger          | {G}                      | 1 | 2 | green     | creature elf scout ranger
            Savannah Lions          | {W}                      | 2 | 1 | white     | creature cat
            Silverback Ape          | {C}{C}{C}{G}{G}          | 5 | 5 | green     | creature ape
            Trained Armodon         | {C}{G}{G}                | 3 | 3 | green     | creature elephant
            Air Elemental           | {C}{C}{C}{U}{U}          | 4 | 4 | blue      | creature elemental
            Fighting Drake          | {C}{C}{U}{U}             | 2 | 4 | blue      | creature drake
            Suntail Hawk            | {W}                      | 1 | 1 | white     | creature bird
            Ardent Militia          | {C}{C}{C}{C}{W}          | 2 | 5 | white     | creature human soldier
            Sabretooth Tiger        | {C}{C}{R}                | 2 | 1 | red       | creature cat
            Archivist               | {C}{C}{U}{U}             | 1 | 1 | blue      | creature human wizard
            Dwarven Demolition Team | {C}{C}{R}                | 1 | 1 | red       | creature dwarf
            Hulking Cyclops         | {C}{C}{C}{R}{R}          | 5 | 5 | red       | creature cyclops
            Spineless Thug          | {C}{B}                   | 2 | 2 | black     | creature phyrexian zombie mercenary
            Master Decoy            | {C}{W}                   | 1 | 2 | white     | creature human soldier
            Tidal Kraken            | {C}{C}{C}{C}{C}{U}{U}{U} | 6 | 6 | blue      | creature kraken
            Gaea's Herald           | {C}{G}                   | 1 | 1 | green     | creature elf
            Deepwood Ghoul          | {C}{C}{B}                | 2 | 1 | black     | creature zombie
            Wall of Stone           | {C}{R}{R}                | 0 | 8 | red       | creature wall
            Sage of Lat-Nam         | {C}{U}                   | 1 | 2 | blue      | creature human artificer
            Serpent Warrior         | {C}{C}{B}                | 3 | 3 | black     | creature snake warrior
            Venerable Monk          | {C}{C}{W}                | 2 | 2 | white     | creature human monk cleric
            Wall of Swords          | {C}{C}{C}{W}             | 3 | 5 | white     | creature wall
            Puppeteer               | {C}{C}{U}                | 1 | 2 | blue      | creature human wizard
            Looming Shade           | {C}{C}{B}                | 1 | 1 | black     | creature shade
            Ridgeline Rager         | {C}{C}{R}                | 1 | 2 | red       | creature beast
            Patagia Golem           | {C}{C}{C}{C}             | 2 | 3 | colorless | artifact creature golem
            Daring Apprentice       | {C}{U}{U}                | 1 | 1 | blue      | creature human wizard
            Maggot Carrier          | {B}                      | 1 | 1 | black     | creature zombie
            Anaba Shaman            | {C}{C}{C}{R}             | 2 | 2 | red       | creature minotaur shaman
            Canopy Spider           | {C}{G}                   | 1 | 3 | green     | creature spider
            Nantuko Disciple        | {C}{C}{C}{G}             | 2 | 2 | green     | creature insect druid
            Shock Troops            | {C}{C}{C}{R}             | 2 | 2 | red       | creature human soldier
            Elvish Scrapper         | {G}                      | 1 | 1 | green     | creature elf
            Ravenous Rats           | {C}{B}                   | 1 | 1 | black     | creature rat
            Seasoned Marshal        | {C}{C}{W}{W}             | 2 | 2 | white     | creature human soldier
            Verduran Enchantress    | {C}{G}{G}                | 0 | 2 | green     | creature human druid
            Elvish Lyrist           | {G}                      | 1 | 1 | green     | creature elf
            Giant Badger            | {C}{G}{G}                | 2 | 2 | green     | creature badger
            Cinder Wall             | {R}                      | 3 | 3 | red       | creature wall
            Swarm of Rats           | {C}{B}                   | 1 | 1 | black     | creature rat
            Fungusaur               | {C}{C}{C}{G}             | 2 | 2 | green     | creature fungus dinosaur
            Orcish Artillery        | {C}{R}{R}                | 1 | 3 | red       | creature orc warrior
            Carrion Wall            | {C}{B}{B}                | 3 | 2 | black     | creature wall
            Elvish Piper            | {C}{C}{C}{G}             | 1 | 1 | green     | creature elf shaman
            Elite Archers           | {C}{C}{C}{C}{C}{W}       | 3 | 3 | white     | creature human soldier archer
            Primeval Force          | {C}{C}{G}{G}{G}          | 8 | 8 | green     | creature elemental
            Sneaky Homunculus       | {C}{U}                   | 1 | 1 | blue      | creature homunculus illusion
            Mogg Sentry             | {R}                      | 1 | 1 | red       | creature goblin warrior
            Lightning Elemental     | {C}{C}{C}{R}             | 4 | 1 | red       | creature elemental
            Bog Imp                 | {C}{B}                   | 1 | 1 | black     | creature imp
            Lone Wolf               | {C}{C}{G}                | 2 | 2 | green     | creature wolf
            Storm Crow              | {C}{U}                   | 1 | 2 | blue      | creature bird
            Abyssal Specter         | {C}{C}{B}{B}             | 2 | 3 | black     | creature specter
            Tundra Wolves           | {W}                      | 1 | 1 | white     | creature wolf
            Plague Beetle           | {B}                      | 1 | 1 | black     | creature insect
            Rushwood Dryad          | {C}{G}                   | 2 | 1 | green     | creature dryad
            Canyon Wildcat          | {C}{R}                   | 2 | 1 | red       | creature cat
            Beast of Burden         | {C}{C}{C}{C}{C}{C}       | 1 | 1 | colorless | artifact creature golem
            Sunweb                  | {C}{C}{C}{W}             | 5 | 6 | white     | creature wall
            Lord of the Undead      | {C}{B}{B}                | 2 | 2 | black     | creature zombie
            Sage Owl                | {C}{U}                   | 1 | 1 | blue      | creature bird
            Rukh Egg                | {C}{C}{C}{R}             | 0 | 3 | red       | creature bird egg
            Avatar of Hope          | {C}{C}{C}{C}{C}{C}{W}{W} | 4 | 9 | white     | creature avatar
            Nekrataal               | {C}{C}{B}{B}             | 2 | 1 | black     | creature human assassin
            Oracle's Attendants     | {C}{C}{C}{W}             | 1 | 5 | white     | creature human soldier
            Aven Flock              | {C}{C}{C}{C}{W}          | 2 | 3 | white     | creature bird soldier
            Spitting Spider         | {C}{C}{C}{G}{G}          | 3 | 5 | green     | creature spider
            Phyrexian Plaguelord    | {C}{C}{C}{B}{B}          | 4 | 4 | black     | creature phyrexian carrier
            Phyrexian Colossus      | {C}{C}{C}{C}{C}{C}{C}    | 8 | 8 | colorless | artifact creature phyrexian golem
            Drudge Skeletons        | {C}{B}                   | 1 | 1 | black     | creature skeleton
            Blinding Angel          | {C}{C}{C}{W}{W}          | 2 | 4 | white     | creature angel
            Viashino Sandstalker    | {C}{R}{R}                | 4 | 2 | red       | creature lizard warrior
            """)
    @Rule({"112.3", "601.2f"})
    void hasItsPrintedCharacteristics(
            Scenario scenario, String card, String mana, int power, int toughness, String color, String types) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        assertThat(game.mana(ALICE)).isEmpty();
        game.resolve();

        assertThat(game.permanent(card))
                .hasPowerToughness(power, toughness)
                .hasExactColors("colorless".equals(color) ? new String[0] : new String[] {color})
                .hasExactTypes(types.split(" "))
                .isControlledBy(ALICE)
                .isUntapped();
    }

    @CardTest({
        "Coral Eel",
        "Eager Cadet",
        "Fugitive Wizard",
        "Giant Octopus",
        "Grizzly Bears",
        "Horned Turtle",
        "Norwood Ranger",
        "Savannah Lions",
        "Silverback Ape",
        "Trained Armodon"
    })
    void hasNoAbilities(Scenario scenario, String card) {
        var game = scenario.player(ALICE, p -> p.battlefield(card)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        assertThat(game.permanent(card)).hasNoAbilities();
    }
}
