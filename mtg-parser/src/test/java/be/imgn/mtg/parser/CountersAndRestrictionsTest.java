package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.card.Layout;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Reads the words about counters, about the cards that an object exiled, and about what players can't do. */
class CountersAndRestrictionsTest {
    private static final String CHARGES = "CountersOn[objects=This[], kind=CHARGE]";

    /** Returns the abilities of a fixture as the model prints them. */
    private static String model(String card) {
        var result = new CardParser().parse(Fixtures.card(card));
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return ((Layout.Normal) ((ParseResult.Parsed) result).definition().layout())
                .face()
                .abilities()
                .toString();
    }

    private static void fails(String typeLine, String text) {
        var face = new FaceData("Test Card", "", typeLine, text, null, null, null, null, List.of());
        var card = new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face));
        assertThat(new CardParser().parse(card)).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule("122.1")
    void readsTheNamesOfCounters() {
        assertThat(model("Altar of Shadows"))
                .contains("PutCounters[objects=This[], amount=Fixed[value=1], kind=CHARGE]");
        assertThat(model("Oblivion Stone"))
                .contains("PutCounters[objects=Subject[index=0], amount=Fixed[value=1], kind=FATE]");
        fails("Artifact", "{T}: Put a doom counter on this artifact.");
        fails("Artifact", "{T}: Put a charge on this artifact.");
    }

    @Test
    @Rule({"118.3", "122.1"})
    void readsCountersThatAreRemoved() {
        var one = "RemoveCounters[objects=This[], amount=Fixed[value=1], kind=PowerToughness[power=1, toughness=1]]";
        assertThat(model("Triskelion")).contains("Cost[components=[" + one + "]]");
        assertThat(model("Clockwork Dragon")).contains("effects=[" + one + "]");
        assertThat(model("Oblivion Stone")).contains("amount=All[], kind=FATE]");
        assertThat(model("Power Conduit")).contains("amount=Fixed[value=1], kind=AnyKind[]]");
        assertThat(model("Jinxed Choker"))
                .contains("ChooseOne[player=You[], options=[[PutCounters[")
                .contains("[RemoveCounters[");
        fails("Artifact Creature — Construct", "Remove a +1/+1 counter: Draw a card.");
        fails("Artifact", "{T}: Remove all fate counters.");
    }

    @Test
    @Rule({"106.4", "122.1", "608.2h"})
    void readsTheNumberOfCounters() {
        assertThat(model("Altar of Shadows")).contains("ForEach[count=" + CHARGES + ", mana=Symbols[symbols=[BLACK]]]");
        assertThat(model("Banshee's Blade")).contains("ForEach[count=" + CHARGES + ", change=AddPowerAndToughness[");
        assertThat(model("Jinxed Choker")).contains("To[amount=" + CHARGES + ", recipients=You[]]");
        assertThat(model("Chalice of the Void"))
                .contains("WithStat[stat=MANA_VALUE, comparison=EQUAL, amount=" + CHARGES + "]")
                .contains("Counter[objects=FromEvent[role=OBJECT]]");
        fails("Artifact", "At the beginning of your first main phase, add {B} for each charge counter.");
        fails("Artifact", "At the beginning of your first upkeep, add {B}.");
    }

    @Test
    @Rule("122.1")
    void readsPermanentsWithAndWithoutACounter() {
        assertThat(model("Oblivion Stone"))
                .contains("Not[filter=OfType[type=LAND]], Not[filter=WithCounter[kind=FATE]]");
        fails("Sorcery", "Destroy each nonland permanent without a fate counter.");
    }

    @Test
    @Rule({"607.2a", "607.2b"})
    void readsTheCardsThatAnObjectExiled() {
        assertThat(model("Synod Sanctum"))
                .contains("Move[objects=ExiledWith[object=This[]], "
                        + "destination=Battlefield[entering=[UnderControlOf[player=You[]]]]]");
        fails("Artifact", "{2}: Return all cards exiled with to the battlefield under your control.");
    }

    @Test
    @Rule({"101.2", "601.3"})
    void readsTheSpellsThatPlayersCantCast() {
        assertThat(model("Grid Monitor"))
                .contains("CantCast[players=You[], spells=Matching[filter=OfType[type=CREATURE]]]");
        assertThat(model("Rule of Law"))
                .contains("CantCast[players=EachPlayer[group=ALL], spells=MoreThanEachTurn[amount=Fixed[value=1]]]");
        fails("Enchantment", "Each player can't cast more than one spell.");
        fails("Enchantment", "You can't cast.");
    }

    @Test
    @Rule({"101.2", "104.2b", "104.3b"})
    void readsWhoCantLoseOrWin() {
        assertThat(model("Platinum Angel"))
                .contains("effects=[CantLose[players=You[]], CantWin[players=EachPlayer[group=OPPONENTS]]]");
        fails("Enchantment", "You can't lose and your opponents can't win the game.");
        fails("Enchantment", "You can't lose the game and opponents can't win the game.");
    }

    @Test
    @Rule({"602.5", "605.1a"})
    void readsTheAbilitiesThatCantBeActivated() {
        assertThat(model("Arrest")).contains("CantBeActivated[sources=Enchanted[], abilities=Any[]]");
        assertThat(model("Damping Matrix"))
                .contains("CantBeActivated[sources=AnyOf[filters=[OfType[type=ARTIFACT], OfType[type=CREATURE]]], "
                        + "abilities=Except[abilities=ManaAbilities[]]]");
        fails("Artifact", "Activated abilities of artifacts and creatures can't be activated unless they're mana.");
        fails(
                "Enchantment — Aura",
                "Enchant creature\nEnchanted creature can't attack or block, and its abilities"
                        + " can't be activated.");
    }

    @Test
    @Rule({"608.2c", "614.1a", "701.6a"})
    void readsWhatHappensToACounteredSpellInstead() {
        assertThat(model("Assert Authority"))
                .contains("effects=[Counter[objects=Subject[index=0]], Apply[effect=Replace["
                        + "event=Countered[objects=Subject[index=0]], replacement=DoInstead[effects=["
                        + "Exile[objects=Subject[index=0], exiling=[]]]], uses=ONCE], "
                        + "duration=None[]]]");
        fails(
                "Instant",
                "Draw a card. If that spell is countered this way, exile it instead of putting it into its"
                        + " owner's graveyard.");
        fails("Instant", "Counter target spell. If that spell is countered this way, exile it.");
    }

    @Test
    @Rule({"701.24c", "701.24d"})
    void readsCardsThatAreShuffledIntoALibrary() {
        assertThat(model("Temporal Cascade"))
                .contains("ShuffleInto[players=EachPlayer[group=ALL], cards=Together[selections=["
                        + "Every[objects=Objects[zone=Hand[player=EachPlayer[group=ALL]], filter=Any[]]], "
                        + "Every[objects=Objects[zone=Graveyard[player=EachPlayer[group=ALL]], filter=Any[]]]]], "
                        + "library=Library[player=EachPlayer[group=ALL]]]");
        fails("Sorcery", "Each player shuffles their hand and graveyard.");
    }

    @Test
    @Rule({"502.3", "611.2a"})
    void readsTheNextUntapStepOfAPlayer() {
        assertThat(model("Blinding Beam"))
                .contains("Apply[effect=DoesntUntap[affected=OfType[type=CREATURE], "
                        + "when=DuringNext[part=Step[step=UNTAP], player=Subject[index=0]]], duration=None[]]");
        fails("Instant", "Creatures don't untap during target player's untap step.");
        fails("Instant", "Creatures don't untap during next untap step.");
    }

    @Test
    @Rule({"505.1a", "509.3d", "702.16a"})
    void readsTheOtherNewWordsOfMirrodin() {
        assertThat(model("Altar of Shadows")).contains("PhaseBegins[phase=PRECOMBAT_MAIN, player=You[]]");
        assertThat(model("Needlebug")).contains("Protection[quality=OfType[type=ARTIFACT]]");
        assertThat(model("Ogre Leadfoot"))
                .contains("Block[blockers=AllOf[filters=[OfType[type=ARTIFACT], OfType[type=CREATURE]]], "
                        + "attackers=This[]]")
                .contains("Destroy[objects=FromEvent[role=OTHER_CREATURE]]");
        assertThat(model("Serum Tank"))
                .contains("Enters[objects=AnyOf[filters=[This[], AllOf[filters=[Other[than=This[]], "
                        + "OfType[type=ARTIFACT]]]]]]");
        assertThat(model("Bosh, Iron Golem")).contains("amount=StatOf[stat=MANA_VALUE, objects=Sacrificed[]]");
        assertThat(model("Auriok Bladewarden"))
                .contains("AddPowerAndToughness[size=Each[amount=StatOf[stat=POWER, objects=This[]]]]");
        assertThat(model("Stalking Stones")).contains("duration=INDEFINITE");
        assertThat(model("Bloodscent")).contains("MustBlock[blockers=Any[], attackers=Subject[index=0]]");
        assertThat(model("Domineer")).contains("ChangeController[player=You[]]");
        fails("Enchantment — Aura", "Enchant artifact creature\nYou control enchanted creature.");
        fails("Creature — Ogre", "Whenever this creature becomes blocked by an artifact creature, destroy it.");
        fails("Creature — Human", "{T}: Target creature gets +X/+X until end of turn, where X is this creature's.");
        fails(
                "Creature — Human",
                "{T}: Target creature gets +1/+1 until end of turn, where X is this creature's power.");
        fails("Land", "{6}: This land becomes a 3/3 Elemental artifact creature.");
        fails("Sorcery", "All creatures able to block target creature do so.");
    }
}
