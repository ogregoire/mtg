package be.imgn.mtg.parser;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.carddata.CardData;
import be.imgn.mtg.carddata.FaceData;
import be.imgn.mtg.fixtures.Fixtures;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.Face;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.DamagePortion;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.CreatureType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import be.imgn.mtg.oracle.value.WordKind;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Compares real cards with their model. */
class CardParserTest {
    private static final Condition ALWAYS = new Condition.Always();
    private static final ObjectFilter CREATURE = new ObjectFilter.OfType(CardType.CREATURE);

    private static ParseResult.Parsed parsed(String card) {
        var result = new CardParser().parse(Fixtures.card(card));
        assertThat(result).isInstanceOf(ParseResult.Parsed.class);
        return (ParseResult.Parsed) result;
    }

    private static Face face(String card) {
        var layout = parsed(card).definition().layout();
        assertThat(layout).isInstanceOf(Layout.Normal.class);
        return ((Layout.Normal) layout).face();
    }

    private static List<Effect> moves(String card) {
        var ability = (Ability.Spell) face(card).abilities().getFirst();
        return ((Instructions.Plain) ability.instructions()).effects();
    }

    private static ParseResult parse(String typeLine, String text) {
        var face = new FaceData("Test Card", "", typeLine, text, null, null, null, null, List.of());
        return new CardParser().parse(new CardData(new UUID(0, 0), "Test Card", "normal", List.of(face)));
    }

    private static Target target(ObjectFilter filter) {
        return new Target(Amount.of(1), new Objects(Zone.BATTLEFIELD, filter));
    }

    @Test
    @Rule({"200.1", "202.1", "205.1", "208.1"})
    void readsEverythingPrintedOnTheCard() {
        assertThat(face("Air Elemental"))
                .isEqualTo(new Face(
                        new Named("Air Elemental"),
                        new PrintedCost.Mana(
                                new ManaCost(List.of(new ManaSymbol.Generic(3), ManaType.BLUE, ManaType.BLUE))),
                        Set.of(),
                        new TypeLine(Set.of(), Set.of(CardType.CREATURE), Set.of(CreatureType.ELEMENTAL)),
                        new Stats.Creature(new PrintedNumber.Fixed(4), new PrintedNumber.Fixed(4)),
                        List.of(KeywordAbility.Simple.FLYING)));
    }

    @Test
    @Rule({"202.1b", "207.2a"})
    void keepsReminderTextOutOfTheModel() {
        assertThat(face("Forest").abilities()).isEmpty();
        assertThat(face("Forest").cost()).isEqualTo(new PrintedCost.None());
        assertThat(parsed("Forest").ignored()).containsExactly("({T}: Add {G}.)");
    }

    @Test
    @Rule("207.2c")
    void keepsAbilityWordsOutOfTheModel() {
        var result = parse("Creature", "Heroic — When this creature enters, draw a card.");
        assertThat(result)
                .isInstanceOfSatisfying(
                        ParseResult.Parsed.class,
                        parsed -> assertThat(parsed.ignored()).containsExactly("Heroic"));
        assertThat(parse("Creature", "Heroism — When this creature enters, draw a card."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"108.3", "400.3"})
    void movesToTheZoneThatTheTextNames() {
        var target = new Selection.Subject(0);
        assertThat(moves("Boomerang"))
                .containsExactly(new Effect.Move(target, new PlayerZone.Hand(new Selection.OwnerOf(target))));
        assertThat(moves("Raise Dead"))
                .containsExactly(new Effect.Move(target, new PlayerZone.Hand(new Selection.You())));
        assertThat(moves("Plow Under"))
                .containsExactly(new Effect.Move(
                        target,
                        new Destination.OnTop(
                                new PlayerZone.Library(new Selection.OwnerOf(new Selection.CurrentObject())))));
        assertThat(moves("Evacuation"))
                .singleElement()
                .extracting(effect -> ((Effect.Move) effect).destination())
                .isEqualTo(new PlayerZone.Hand(new Selection.OwnerOf(new Selection.CurrentObject())));
    }

    @Test
    @Rule({"608.2k", "115.1"})
    void findsWhatWordsReferTo() {
        assertThat(face("Chastise").abilities())
                .containsExactly(new Ability.Spell(new Instructions.Plain(
                        List.of(target(new ObjectFilter.AllOf(List.of(ObjectFilter.State.ATTACKING, CREATURE)))),
                        List.of(
                                new Effect.Destroy(new Selection.Subject(0)),
                                new Effect.GainLife(
                                        new Selection.You(),
                                        new Amount.StatOf(Stat.POWER, new Selection.Subject(0)))))));
        assertThat(face("Abyssal Specter").abilities())
                .last()
                .isEqualTo(new Ability.Triggered(
                        new EventPattern.DealsDamage(
                                ObjectFilter.self(),
                                new DamageRecipients.Players(new Selection.Each(PlayerGroup.ALL)),
                                DamageKind.ANY),
                        ALWAYS,
                        Instructions.of(new Effect.Discard(
                                new Selection.FromEvent(EventRole.PLAYER),
                                new Discarded.CardsOfChoice(Amount.of(1))))));
    }

    @Test
    @Rule({"109.5", "608.2c"})
    void givesEveryActionOfAListTheSameSubject() {
        assertThat(players("Mind Drain"))
                .containsExactly(
                        new Selection.Subject(0),
                        new Selection.Subject(0),
                        new Selection.Subject(0),
                        new Selection.You());
        var everyone = new Selection.Each(PlayerGroup.ALL);
        assertThat(players("Smallpox")).containsExactly(everyone, everyone, everyone, everyone);
        assertThat(parse("Sorcery", "Discards a card.")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Sorcery", "Target player discard a card.")).isInstanceOf(ParseResult.Failed.class);
    }

    private static List<Selection> players(String card) {
        return face(card).abilities().stream()
                .flatMap(ability -> ability instanceof Ability.Spell(Instructions.Plain plain)
                        ? plain.effects().stream()
                        : Stream.empty())
                .<Selection>map(effect -> switch (effect) {
                    case Effect.Discard discard -> discard.players();
                    case Effect.Mill mill -> mill.players();
                    case Effect.LoseLife lose -> lose.players();
                    case Effect.GainLife gain -> gain.players();
                    case Effect.Sacrifice sacrifice -> sacrifice.players();
                    default -> throw new AssertionError(effect);
                })
                .toList();
    }

    @Test
    @Rule("702.16g")
    void readsProtectionFromSeveralColors() {
        assertThat(face("Oversoul of Dusk").abilities())
                .containsExactly(
                        new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.BLUE)),
                        new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.BLACK)),
                        new KeywordAbility.Protection(new ObjectFilter.OfColor(Color.RED)));
    }

    @Test
    @Rule({"202.3", "208.3"})
    void failsIfAQualityMayBelongToOneAlternative() {
        assertThat(List.of(
                        "Destroy target artifact, enchantment, or creature with flying.",
                        "Destroy target artifact or creature with power 4 or greater."))
                .allSatisfy(text -> assertThat(parse("Instant", text)).isInstanceOf(ParseResult.Failed.class));
        assertThat(List.of(
                        "Destroy target artifact or enchantment with mana value 3 or less.",
                        "Destroy target attacking or blocking creature with power 3 or less."))
                .allSatisfy(text -> assertThat(parse("Instant", text)).isInstanceOf(ParseResult.Parsed.class));
    }

    @Test
    void failsIfAWordCanReferToSeveralThings() {
        assertThat(parse(
                        "Creature",
                        "When this creature enters, destroy target land. You gain life equal to its power."))
                .isInstanceOfSatisfying(
                        ParseResult.Failed.class,
                        failure -> assertThat(failure.reason()).startsWith("\"it\" can refer to 2 things"));
    }

    @Test
    @Rule({"602.1", "118.12a"})
    void readsActivatedAbilities() {
        var pay = new Cost(List.of(new CostComponent.Mana(new ManaCost(List.of(new ManaSymbol.Generic(1))))));
        var spell = new Target(Amount.of(1), new Objects(Zone.STACK, ObjectFilter.State.SPELL));
        assertThat(face("Spiketail Hatchling").abilities())
                .last()
                .isEqualTo(new Ability.Activated(
                        new Cost(List.of(new CostComponent.Sacrifice(new Selection.This()))),
                        new Instructions.Plain(
                                List.of(spell),
                                List.of(new Effect.If(
                                        new Condition.Unless(new Condition.Pays(
                                                new Selection.ControllerOf(new Selection.Subject(0)), pay)),
                                        List.of(new Effect.Counter(new Selection.Subject(0))),
                                        List.of()))),
                        List.of()));
    }

    @Test
    @Rule({"109.2", "611.3"})
    void readsStaticAbilities() {
        var others = new ObjectFilter.AllOf(
                List.of(new ObjectFilter.Not(ObjectFilter.self()), new ObjectFilter.OfSubtype(CreatureType.GOBLIN)));
        assertThat(face("Goblin King").abilities())
                .containsExactly(new Ability.Static(
                        ALWAYS,
                        new Continuous.Modify(
                                new Selection.Every(new Objects(Zone.BATTLEFIELD, others)),
                                List.of(
                                        new Modification.AddPowerAndToughness(new Size.Each(Amount.of(1))),
                                        new Modification.GainAbility(new KeywordAbility.Landwalk(
                                                new ObjectFilter.OfSubtype(LandType.MOUNTAIN)))))));
    }

    @Test
    @Rule("611.2")
    void readsEffectsThatLast() {
        assertThat(face("Giant Growth").abilities())
                .containsExactly(new Ability.Spell(new Instructions.Plain(
                        List.of(target(CREATURE)),
                        List.of(new Effect.Apply(
                                new Continuous.Modify(
                                        new Selection.Subject(0),
                                        List.of(new Modification.AddPowerAndToughness(new Size.Each(Amount.of(3))))),
                                Duration.Fixed.UNTIL_END_OF_TURN)))));
    }

    @Test
    @Rule("700.2")
    void readsModesWithTheirOwnTargets() {
        var damage = new Effect.DealDamage(new Selection.This(), Amount.of(2), new Selection.Subject(0));
        assertThat(parse("Instant", "Choose one —\n• Destroy target land.\n• Test Card deals 2 damage to any target."))
                .isInstanceOfSatisfying(
                        ParseResult.Parsed.class,
                        parsed -> assertThat(parsed.definition())
                                .extracting(card ->
                                        ((Layout.Normal) card.layout()).face().abilities())
                                .isEqualTo(List.of(new Ability.Spell(new Instructions.Modal(
                                        Amount.of(1),
                                        List.of(
                                                new Instructions.Plain(
                                                        List.of(target(new ObjectFilter.OfType(CardType.LAND))),
                                                        List.of(new Effect.Destroy(new Selection.Subject(0)))),
                                                new Instructions.Plain(
                                                        List.of(new Target(Amount.of(1), new TargetKind.AnyTarget())),
                                                        List.of(damage))))))));
    }

    @Test
    @Rule({"608.2c", "701.19c"})
    void readsWhatCannotBeRegenerated() {
        var creatures = new Selection.Every(new Objects(Zone.BATTLEFIELD, CREATURE));
        assertThat(face("Wrath of God").abilities())
                .containsExactly(new Ability.Spell(new Instructions.Plain(
                        List.of(creatures),
                        List.of(
                                new Effect.Destroy(new Selection.Subject(0)),
                                new Effect.CantBeRegenerated(new Selection.Subject(0))))));
        assertThat(parse("Sorcery", "Draw a card. It can't be regenerated.")).isInstanceOf(ParseResult.Failed.class);
        assertThat(parse("Sorcery", "Destroy target creature. It can't be regenerated this turn."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    void showsTheTextThatFailed() {
        assertThat(parse("Creature", "Flying\nWhen this creature enters, draw a card. Do a little dance."))
                .isInstanceOfSatisfying(ParseResult.Failed.class, failure -> {
                    assertThat(failure.face()).isEqualTo("Test Card");
                    assertThat(failure.text()).isEqualTo("Do a little dance.");
                });
    }

    @Test
    @Rule({"118.12", "118.12a"})
    void readsPaymentsDuringResolution() {
        assertThat(face("Iron Star").abilities())
                .containsExactly(new Ability.Triggered(
                        new EventPattern.SpellCast(
                                new ObjectFilter.OfColor(Color.RED), new Selection.Each(PlayerGroup.ALL)),
                        ALWAYS,
                        Instructions.of(new Effect.If(
                                new Condition.Pays(
                                        new Selection.You(),
                                        new Cost(List.of(new CostComponent.Mana(
                                                new ManaCost(List.of(new ManaSymbol.Generic(1))))))),
                                List.of(new Effect.GainLife(new Selection.You(), Amount.of(1))),
                                List.of()))));
        assertThat(parse("Creature", "When this creature enters, you may {1}. If you do, draw a card."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule("120.1")
    void readsDamageToSeveralGroupsAtOnce() {
        assertThat(face("Inferno").abilities())
                .containsExactly(new Ability.Spell(Instructions.of(new Effect.DealDamage(
                        new Selection.This(),
                        List.of(new DamagePortion(
                                Amount.of(6),
                                new Selection.Together(List.of(
                                        new Selection.Every(new Objects(Zone.BATTLEFIELD, CREATURE)),
                                        new Selection.Each(PlayerGroup.ALL)))))))));
    }

    @Test
    void rejectsTextThatAlreadyContainsTheSelfReference() {
        assertThat(parse("Instant", "~ deals 2 damage to any target."))
                .isInstanceOfSatisfying(
                        ParseResult.Failed.class,
                        failure -> assertThat(failure.reason()).isEqualTo("The oracle text already contains ~"));
    }

    @Test
    @Rule({"701.20a", "701.23a", "701.24a"})
    void readsASearch() {
        assertThat(face("Merchant Scroll").abilities())
                .containsExactly(new Ability.Spell(Instructions.of(
                        new Effect.Search(
                                new Selection.You(),
                                new PlayerZone.Library(new Selection.You()),
                                Amount.of(1),
                                new ObjectFilter.AllOf(List.of(
                                        new ObjectFilter.OfColor(Color.BLUE),
                                        new ObjectFilter.OfType(CardType.INSTANT)))),
                        new Effect.Reveal(new Selection.You(), new Selection.Found()),
                        new Effect.Move(new Selection.Found(), new PlayerZone.Hand(new Selection.You())),
                        new Effect.Shuffle(new Selection.You()))));
        assertThat(parse("Sorcery", "Put that card into your hand.")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"509.3b", "509.3d", "603.7a", "603.7c"})
    void readsADelayedAbilityAboutTheOtherCreature() {
        assertThat(face("Deathgazer").abilities())
                .singleElement()
                .isInstanceOfSatisfying(
                        Ability.Triggered.class,
                        ability -> assertThat(ability.instructions())
                                .isEqualTo(new Instructions.Plain(
                                        List.of(new Selection.FromEvent(EventRole.OTHER_CREATURE)),
                                        List.of(new Effect.Delay(
                                                new Ability.Triggered(
                                                        new EventPattern.TurnPartBegins(
                                                                TurnPart.END_OF_COMBAT,
                                                                new Selection.Each(PlayerGroup.ALL)),
                                                        ALWAYS,
                                                        Instructions.of(new Effect.Destroy(new Selection.Subject(0)))),
                                                new Duration.None())))));
    }

    @Test
    @Rule({"111.3", "111.4"})
    void readsTokens() {
        assertThat(parse(
                        "Sorcery",
                        "Create two 1/1 white and black Bird Soldier creature tokens with flying and haste."))
                .isInstanceOf(ParseResult.Parsed.class);
        assertThat(parse("Sorcery", "Create two 1/1 white Bird Soldier tokens with flying."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"113.6g", "701.6a"})
    void aSorceryCanHaveAStaticAbility() {
        assertThat(face("Obliterate").abilities())
                .first()
                .isEqualTo(new Ability.Static(ALWAYS, new Continuous.CantBeCountered(ObjectFilter.self())));
    }

    @Test
    @Rule({"609.7a", "615.9"})
    void readsAChosenSource() {
        assertThat(face("Circle of Protection: Red").abilities())
                .singleElement()
                .isInstanceOfSatisfying(
                        Ability.Activated.class,
                        ability -> assertThat(ability.instructions())
                                .isInstanceOfSatisfying(
                                        Instructions.Plain.class,
                                        plain -> assertThat(plain.effects())
                                                .first()
                                                .isEqualTo(new Effect.ChooseSource(
                                                        new Selection.You(), new ObjectFilter.OfColor(Color.RED)))));
        assertThat(parse("Instant", "A source of your choice deals 1 damage to any target."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule("113.3a")
    void aSorceryCanHaveAnActivatedAbility() {
        assertThat(face("Hammer of Bogardan").abilities())
                .last()
                .isInstanceOfSatisfying(
                        Ability.Activated.class,
                        ability -> assertThat(ability.limits()).hasSize(1));
    }

    private static List<Effect> spell(String card) {
        var ability = face(card).abilities().getFirst();
        assertThat(ability).isInstanceOf(Ability.Spell.class);
        var instructions = ((Ability.Spell) ability).instructions();
        assertThat(instructions).isInstanceOf(Instructions.Plain.class);
        return ((Instructions.Plain) instructions).effects();
    }

    @Test
    @Rule("601.2d")
    void readsDividedDamage() {
        assertThat(spell("Pyrotechnics"))
                .containsExactly(
                        new Effect.DealDividedDamage(new Selection.This(), Amount.of(4), new Selection.Subject(0)));
        assertThat(parse("Sorcery", "~ deals 4 damage divided evenly among any number of targets."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"608.2f", "613.4c"})
    void readsAChangeOfEachObject() {
        var one = new Selection.CurrentObject();
        var count = new Amount.Count(new Objects(
                Zone.BATTLEFIELD,
                new ObjectFilter.AllOf(List.of(
                        CREATURE,
                        new ObjectFilter.Not(new ObjectFilter.Among(one)),
                        new ObjectFilter.SharesWith(Characteristic.CREATURE_TYPE, one)))));
        assertThat(face("Coat of Arms").abilities())
                .containsExactly(new Ability.Static(
                        ALWAYS,
                        new Continuous.Modify(
                                new Selection.Every(new Objects(Zone.BATTLEFIELD, CREATURE)),
                                List.of(new Modification.ForEach(
                                        count, new Modification.AddPowerAndToughness(new Size.Each(Amount.of(1))))))));
        assertThat(parse("Artifact", "Each creature gets +1/+1 for each other creature that shares a color with it."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"612.2", "705.2"})
    void readsProcessesAndTextChanges() {
        assertThat(spell("Mana Clash")).singleElement().isInstanceOf(Effect.Repeat.class);
        assertThat(spell("Thieves' Auction")).last().isInstanceOf(Effect.Repeat.class);
        assertThat(spell("Mind Bend"))
                .singleElement()
                .isEqualTo(new Effect.Apply(
                        new Continuous.Modify(
                                new Selection.Subject(0),
                                List.of(new Modification.ReplaceWord(
                                        Set.of(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)))),
                        Duration.Fixed.INDEFINITE));
        assertThat(parse("Sorcery", "Exile all permanents. Repeat this process."))
                .isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"115.7a", "603.2"})
    void readsCausesAndSingleTargets() {
        assertThat(spell("Deflection")).containsExactly(new Effect.ChangeTarget(new Selection.Subject(0)));
        assertThat(face("Guerrilla Tactics").abilities())
                .last()
                .isInstanceOfSatisfying(
                        Ability.Triggered.class,
                        ability -> assertThat(ability.event())
                                .isEqualTo(new EventPattern.CausedBy(
                                        new EventPattern.Discard(new Selection.You(), ObjectFilter.self()),
                                        new ObjectFilter.ControlledBy(new Selection.Each(PlayerGroup.OPPONENTS)))));
        assertThat(parse("Instant", "Change a target of target spell.")).isInstanceOf(ParseResult.Failed.class);
    }

    @Test
    @Rule({"109.2", "201.5", "303.4b"})
    void rejectsWordsThatContradictTheCard() {
        assertThat(List.of(
                        parse("Enchantment — Aura", "Enchant creature\nEnchanted land can't attack or block."),
                        parse("Enchantment — Aura", "Enchant Swamp\nEnchanted creature gets +1/+1."),
                        parse(
                                "Enchantment — Aura",
                                "Enchant land\nEnchanted land is a 5/6 green Treefolk creature"
                                        + " that's still an artifact."),
                        parse("Land", "This artifact enters tapped."),
                        parse("Artifact", "{4}, {T}: This creature deals 4 damage to any target."),
                        parse(
                                "Instant",
                                "Until end of turn, all lands become 2/2 creatures. They're still artifacts.")))
                .allSatisfy(result -> assertThat(result).isInstanceOf(ParseResult.Failed.class));
        assertThat(parse("Land", "This land enters tapped.")).isInstanceOf(ParseResult.Parsed.class);
    }

    @Test
    @Rule("120.1")
    void readsWhichDamageCounts() {
        assertThat(damageKind("Blinding Angel")).isEqualTo(DamageKind.COMBAT);
        assertThat(damageKind("Abyssal Specter")).isEqualTo(DamageKind.ANY);
        assertThat(damageKind("Thieving Magpie")).isEqualTo(DamageKind.ANY);
    }

    private static DamageKind damageKind(String card) {
        return face(card).abilities().stream()
                .flatMap(ability -> ability instanceof Ability.Triggered triggered
                                && triggered.event() instanceof EventPattern.DealsDamage damage
                        ? Stream.of(damage.kind())
                        : Stream.empty())
                .findFirst()
                .orElseThrow();
    }
}
