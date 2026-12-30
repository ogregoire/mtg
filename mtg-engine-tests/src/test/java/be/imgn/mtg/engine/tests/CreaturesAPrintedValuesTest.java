package be.imgn.mtg.engine.tests;

import static be.imgn.mtg.engine.testing.Answers.attacking;
import static be.imgn.mtg.engine.testing.GameCardAssert.assertThat;
import static be.imgn.mtg.engine.testing.Player.ALICE;
import static be.imgn.mtg.engine.testing.Player.BOB;
import static be.imgn.mtg.engine.testing.Step.COMBAT_DAMAGE;
import static be.imgn.mtg.engine.testing.Step.DECLARE_ATTACKERS;
import static be.imgn.mtg.engine.testing.Step.PRECOMBAT_MAIN;
import static be.imgn.mtg.engine.testing.Step.UPKEEP;
import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.testing.CardTest;
import be.imgn.mtg.engine.testing.Scenario;

/** What every creature is, and what the ones without abilities do. */
class CreaturesAPrintedValuesTest {
    private static String[] words(String list) {
        return list.isEmpty() ? new String[0] : list.split(", ");
    }

    @CardTest(table = """
            Balduvian Barbarians | {C}{R}{R}             | 3 | 2 | red   | creature, human, barbarian
            Craw Wurm            | {C}{C}{C}{C}{G}{G}    | 6 | 4 | green | creature, wurm
            Enormous Baloth      | {C}{C}{C}{C}{C}{C}{G} | 7 | 7 | green | creature, beast
            Giant Cockroach      | {C}{C}{C}{B}          | 4 | 2 | black | creature, insect
            Glory Seeker         | {C}{W}                | 2 | 2 | white | creature, human, soldier
            Hill Giant           | {C}{C}{C}{R}          | 3 | 3 | red   | creature, giant
            Moss Monster         | {C}{C}{C}{G}{G}       | 3 | 6 | green | creature, elemental
            Phyrexian Hulk       | {C}{C}{C}{C}{C}{C}    | 5 | 4 |       | artifact, creature, phyrexian, golem
            Scathe Zombies       | {C}{C}{B}             | 2 | 2 | black | creature, zombie
            Spined Wurm          | {C}{C}{C}{C}{G}       | 5 | 4 | green | creature, wurm
            Vizzerdrix           | {C}{C}{C}{C}{C}{C}{U} | 6 | 6 | blue  | creature, rabbit, beast
            Dusk Imp             | {C}{C}{B}             | 2 | 1 | black | creature, imp
            Sea Eagle            | {C}{U}                | 1 | 1 | blue  | creature, bird
            Wind Drake           | {C}{C}{U}             | 2 | 2 | blue  | creature, drake
            Standing Troops      | {C}{C}{W}             | 1 | 4 | white | creature, human, soldier
            Fyndhorn Elder       | {C}{C}{G}             | 1 | 1 | green | creature, elf, druid
            Diving Griffin       | {C}{W}{W}             | 2 | 2 | white | creature, griffin
            Goblin Raider        | {C}{R}                | 2 | 2 | red   | creature, goblin, warrior
            Ogre Taskmaster      | {C}{C}{C}{R}          | 4 | 3 | red   | creature, ogre
            Horned Troll         | {C}{C}{G}             | 2 | 2 | green | creature, troll
            Phantom Warrior      | {C}{U}{U}             | 2 | 2 | blue  | creature, illusion, warrior
            Goblin Glider        | {C}{R}                | 1 | 1 | red   | creature, goblin
            Royal Assassin       | {C}{B}{B}             | 1 | 1 | black | creature, human, assassin
            Birds of Paradise    | {G}                   | 0 | 1 | green | creature, bird
            Merchant of Secrets  | {C}{C}{U}             | 1 | 1 | blue  | creature, human, wizard
            Eastern Paladin      | {C}{C}{B}{B}          | 3 | 3 | black | creature, phyrexian, zombie, knight
            Staunch Defenders    | {C}{C}{C}{W}{W}       | 3 | 4 | white | creature, human, soldier
            Western Paladin      | {C}{C}{B}{B}          | 3 | 3 | black | creature, phyrexian, zombie, knight
            Goblin King          | {C}{R}{R}             | 2 | 2 | red   | creature, goblin
            Honor Guard          | {W}                   | 1 | 1 | white | creature, human, soldier
            Primeval Shambler    | {C}{C}{C}{C}{B}       | 3 | 3 | black | creature, horror, mercenary
            Angel of Mercy       | {C}{C}{C}{C}{W}       | 3 | 3 | white | creature, angel
            Vampiric Spirit      | {C}{C}{B}{B}          | 4 | 3 | black | creature, spirit
            Wall of Spears       | {C}{C}{C}             | 2 | 3 |       | artifact, creature, wall
            Vine Trellis         | {C}{G}                | 0 | 4 | green | creature, plant, wall
            Intrepid Hero        | {C}{C}{W}             | 1 | 1 | white | creature, human, soldier
            Giant Spider         | {C}{C}{C}{G}          | 2 | 4 | green | creature, spider
            Shivan Dragon        | {C}{C}{C}{C}{R}{R}    | 5 | 5 | red   | creature, dragon
            Lava Hounds          | {C}{C}{R}{R}          | 4 | 4 | red   | creature, dog
            Lesser Gargadon      | {C}{C}{R}{R}          | 6 | 4 | red   | creature, beast
            Orcish Spy           | {R}                   | 1 | 1 | red   | creature, orc, rogue
            Temporal Adept       | {C}{U}{U}             | 1 | 1 | blue  | creature, human, wizard
            Emperor Crocodile    | {C}{C}{C}{G}          | 5 | 5 | green | creature, crocodile
            Coastal Hornclaw     | {C}{C}{C}{C}{U}       | 3 | 3 | blue  | creature, bird
            Sword Dancer         | {C}{W}                | 1 | 2 | white | creature, human, rebel
            Serra Angel          | {C}{C}{C}{W}{W}       | 4 | 4 | white | creature, angel
            Yavimaya Enchantress | {C}{C}{G}             | 2 | 2 | green | creature, human, druid
            Foratog              | {C}{C}{G}             | 1 | 2 | green | creature, atog
            Sea Monster          | {C}{C}{C}{C}{U}{U}    | 6 | 6 | blue  | creature, serpent
            Fallen Angel         | {C}{C}{C}{B}{B}       | 3 | 3 | black | creature, angel
            Crossbow Infantry    | {C}{W}                | 1 | 1 | white | creature, human, soldier, archer
            Master Healer        | {C}{C}{C}{C}{W}       | 1 | 4 | white | creature, human, cleric
            Samite Healer        | {C}{W}                | 1 | 1 | white | creature, human, cleric
            Elite Javelineer     | {C}{C}{W}             | 2 | 2 | white | creature, human, soldier
            Angelic Page         | {C}{W}                | 1 | 1 | white | creature, angel, spirit
            Goblin Chariot       | {C}{C}{R}             | 2 | 2 | red   | creature, goblin, warrior
            Raging Goblin        | {R}                   | 1 | 1 | red   | creature, goblin, berserker
            Llanowar Behemoth    | {C}{C}{C}{G}{G}       | 4 | 4 | green | creature, elemental
            Mahamoti Djinn       | {C}{C}{C}{C}{U}{U}    | 5 | 6 | blue  | creature, djinn
            Thorn Elemental      | {C}{C}{C}{C}{C}{G}{G} | 7 | 7 | green | creature, elemental
            Wall of Air          | {C}{U}{U}             | 1 | 5 | blue  | creature, wall
            Bog Wraith           | {C}{C}{C}{B}          | 3 | 3 | black | creature, wraith
            Gluttonous Zombie    | {C}{C}{C}{C}{B}       | 3 | 3 | black | creature, zombie
            Severed Legion       | {C}{B}{B}             | 2 | 2 | black | creature, zombie
            Gravedigger          | {C}{C}{C}{B}          | 2 | 2 | black | creature, zombie
            Elvish Pioneer       | {G}                   | 1 | 1 | green | creature, elf, druid
            Hunted Wumpus        | {C}{C}{C}{G}          | 6 | 6 | green | creature, beast
            Bloodshot Cyclops    | {C}{C}{C}{C}{C}{R}    | 4 | 4 | red   | creature, cyclops, giant
            Deathgazer           | {C}{C}{C}{B}          | 2 | 2 | black | creature, lizard
            Wood Elves           | {C}{C}{G}             | 1 | 1 | green | creature, elf, scout
            Elvish Champion      | {C}{G}{G}             | 2 | 2 | green | creature, elf
            Lhurgoyf             | {C}{C}{G}{G}          | 0 | 1 | green | creature, lhurgoyf
            Aven Fisher          | {C}{C}{C}{U}          | 2 | 2 | blue  | creature, bird, soldier
            Fleeting Image       | {C}{C}{U}             | 2 | 1 | blue  | creature, illusion
            Aven Cloudchaser     | {C}{C}{C}{W}          | 2 | 2 | white | creature, bird, soldier
            Thieving Magpie      | {C}{C}{U}{U}          | 1 | 3 | blue  | creature, bird
            Okk                  | {C}{R}                | 4 | 4 | red   | creature, goblin
            Spiketail Hatchling  | {C}{U}                | 1 | 1 | blue  | creature, drake
            Razorfoot Griffin    | {C}{C}{C}{W}          | 2 | 2 | white | creature, griffin
            Two-Headed Dragon    | {C}{C}{C}{C}{R}{R}    | 4 | 4 | red   | creature, dragon
            Rhox                 | {C}{C}{C}{C}{G}{G}    | 5 | 5 | green | creature, rhino, beast
            """)
    @Rule({"105.2", "202.1", "208.1", "601.2h"})
    void costsItsManaAndHasItsCharacteristics(
            Scenario scenario, String card, String mana, int power, int toughness, String color, String types) {
        var game =
                scenario.player(ALICE, p -> p.hand(card).mana(mana)).player(BOB).startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);

        assertThat(game.mana(ALICE)).isEmpty();
        assertThat(game.onStack(card))
                .hasPowerToughness(power, toughness)
                .hasExactColors(words(color))
                .hasExactTypes(words(types));
    }

    @CardTest(table = """
            Balduvian Barbarians | {C}{R}{R}             | 3
            Craw Wurm            | {C}{C}{C}{C}{G}{G}    | 6
            Enormous Baloth      | {C}{C}{C}{C}{C}{C}{G} | 7
            Giant Cockroach      | {C}{C}{C}{B}          | 4
            Glory Seeker         | {C}{W}                | 2
            Hill Giant           | {C}{C}{C}{R}          | 3
            Moss Monster         | {C}{C}{C}{G}{G}       | 3
            Phyrexian Hulk       | {C}{C}{C}{C}{C}{C}    | 5
            Scathe Zombies       | {C}{C}{B}             | 2
            Spined Wurm          | {C}{C}{C}{C}{G}       | 5
            Vizzerdrix           | {C}{C}{C}{C}{C}{C}{U} | 6
            """)
    @Rule({"302.6", "508.1a", "510.1b"})
    void attacksFromTheNextTurnOfItsController(Scenario scenario, String card, String mana, int power) {
        var game = scenario.player(ALICE, p -> p.hand(card).mana(mana).battlefield("Grizzly Bears"))
                .player(BOB)
                .startAt(ALICE, PRECOMBAT_MAIN);

        game.cast(ALICE, card);
        game.resolve();
        assertThat(game.permanent(card)).hasNoAbilities().isControlledBy(ALICE).isUntapped();
        game.assertIllegal("attack", () -> game.advanceTo(DECLARE_ATTACKERS, attacking(card)));

        game.advanceTo(ALICE, UPKEEP);
        game.advanceTo(DECLARE_ATTACKERS, attacking(card));
        assertThat(game.permanent(card)).isAttacking().isTapped();
        game.advanceTo(COMBAT_DAMAGE);
        assertThat(game.life(BOB)).isEqualTo(20 - power);
        assertThat(game.life(ALICE)).isEqualTo(20);
    }
}
