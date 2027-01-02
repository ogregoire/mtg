package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.gaia.core.collect.Sets;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.ActivatedAbilities;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CostChange;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.ManaUse;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Spells;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.EventRole;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.type.TypeLine;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

/** The effects of static abilities. */
@Rule("113.3d")
final class Statics {
    static final ObjectFilter ANY = new ObjectFilter.Any();

    /** Only creatures can block, so only all creatures are told to block if able. */
    @Rule("509.1a")
    static final ObjectFilter CREATURES = new ObjectFilter.OfType(CardType.CREATURE);

    @Rule({"120.3a", "614.1a"})
    static final Parser<Continuous> MINIMUM_LIFE = sequence(
            phrase("damage that would reduce your life total to less than").then(number()),
            phrase("reduces it to").then(number()).followedBy(phrase("instead")),
            (minimum, total) -> new Continuous.Replace(
                    new EventPattern.DamageLowersLife(new Selection.You(), Amount.of(minimum)),
                    new Replacement.LowerLifeTo(Amount.of(total)),
                    Uses.ALWAYS));

    @Rule("701.20a")
    static final Parser<Continuous> REVEALED_HANDS = anyOf(
                    phrase("Your opponents").thenReturn(PlayerGroup.OPPONENTS),
                    phrase("Players").thenReturn(PlayerGroup.ALL))
            .followedBy(phrase("play with their hands revealed"))
            .map(group -> new Continuous.PlayWithRevealed(new Selection.Every(
                    new Objects(new PlayerZone.Hand(new Selection.EachPlayer(group)), new ObjectFilter.Any()))));

    /** What a player does instead of drawing, after "If a player would draw a card,". */
    @Rule({"121.6", "406.3", "608.2d", "614.1a"})
    static final Parser<Replacement> INSTEAD_OF_DRAWING = Parser.<Replacement>anyOf(
            phrase("they reveal it instead")
                    .then(string("."))
                    .then(phrase("Then any other player may pay"))
                    .then(Amounts.NUMBER)
                    .followedBy(phrase("life"))
                    .followedBy(".")
                    .followedBy(phrase("If a player does, put that card into its owner's graveyard"))
                    .followedBy(".")
                    .followedBy(phrase("Otherwise, that player draws a card"))
                    .map(Statics::revealedAndBought),
            phrase("that player exiles the top card of one of their opponents' libraries")
                    .then(phrase("face down")
                            .<Exiling>thenReturn(new Exiling.FaceDown())
                            .optional())
                    .followedBy(phrase("instead"))
                    .map(Statics::exiledFromOpponent));

    /** A draw that is replaced: others can prevent it by paying life, or the player exiles a card of an opponent. */
    @Rule({"121.6", "614.1a"})
    static final Parser<Continuous> DRAW_REPLACEMENT = phrase("player would draw a card")
            .followedBy(",")
            .then(INSTEAD_OF_DRAWING)
            .map(replacement -> new Continuous.Replace(
                    new EventPattern.CardDraw(new Selection.EachPlayer(PlayerGroup.ALL)), replacement, Uses.ALWAYS));

    /** Coins that are flipped instead of one coin, some of which are ignored, after "If you". */
    @Rule({"614.1a", "705.3"})
    static final Parser<Continuous> COIN_REPLACEMENT = sequence(
            phrase("would flip a coin")
                    .followedBy(",")
                    .then(phrase("instead flip"))
                    .then(Amounts.NUMBER)
                    .followedBy(phrase("coins")),
            phrase("and ignore").then(Amounts.NUMBER),
            (flipped, ignored) -> new Continuous.Replace(
                    new EventPattern.CoinFlip(new Selection.You()),
                    new Replacement.DoInstead(List.of(
                            new Effect.FlipCoins(new Selection.You(), flipped),
                            new Effect.IgnoreCoins(new Selection.You(), ignored))),
                    Uses.ALWAYS));

    /** What happens to damage that a source would deal, after the words that name the source. */
    @Rule({"614.1a", "615.1a"})
    static final Parser<Function<ObjectFilter, Continuous>> DAMAGE_TO = phrase("would deal damage to")
            .then(Parser.<Function<ObjectFilter, Continuous>>anyOf(
                    phrase("you, prevent")
                            .then(Amounts.NUMBER)
                            .followedBy(phrase("of that damage"))
                            .map(amount -> sources -> new Continuous.Prevent(
                                    new EventPattern.DealsDamage(
                                            sources, new DamageRecipients.Players(new Selection.You()), DamageKind.ANY),
                                    new Prevented.Part(amount),
                                    Uses.ALWAYS)),
                    phrase("a permanent or player, it deals double that damage to that permanent or player instead")
                            .thenReturn(sources -> new Continuous.Replace(
                                    new EventPattern.DealsDamage(
                                            sources,
                                            new DamageRecipients.Either(List.of(
                                                    new Objects(Zone.BATTLEFIELD, ANY),
                                                    new DamageRecipients.Players(
                                                            new Selection.EachPlayer(PlayerGroup.ALL)))),
                                            DamageKind.ANY),
                                    new Replacement.MultiplyDamage(Amount.of(2)),
                                    Uses.ALWAYS))));

    /** Damage of a source, after its article: "source" is any source, and a description is one of permanents. */
    @Rule({"609.7", "614.1a"})
    static final Parser<Continuous> DAMAGE_REPLACEMENT = sequence(
            anyOf(phrase("source").thenReturn(ANY), Nouns.PERMANENT),
            DAMAGE_TO,
            (sources, replacement) -> replacement.apply(sources));

    /** What is replaced, after "If a": the draw of a player, or the damage of a source. */
    @Rule("614.1a")
    static final Parser<Continuous> REPLACEMENT_OF_A = anyOf(DRAW_REPLACEMENT, DAMAGE_REPLACEMENT);

    /** What is replaced, after "If": each alternative begins with a word of its own. */
    @Rule("614.1a")
    static final Parser<Continuous> REPLACEMENT = anyOf(
            phrase("a").then(REPLACEMENT_OF_A),
            phrase("an").then(DAMAGE_REPLACEMENT),
            phrase("you").then(COIN_REPLACEMENT));

    @Rule({"208.2a", "604.3"})
    static final Parser<Size> DEFINED_SIZE = string("'s")
            .then(phrase("power"))
            .then(Parser.<Size>anyOf(
                    phrase("and toughness are each equal to")
                            .then(Amounts.THE_NUMBER_OF)
                            .map(Size.Each::new),
                    sequence(
                            phrase("is equal to").then(Amounts.THE_NUMBER_OF),
                            phrase("and its toughness is equal to that number plus 1")
                                    .optional(),
                            (number, plusOne) -> plusOne.isEmpty()
                                    ? new Size.Power(number)
                                    : new Size.PowerAndToughness(
                                            number, new Amount.Sum(List.of(number, Amount.of(1)))))));

    @Rule({"607.2d", "614.12"})
    static final Parser<Continuous> CHOICE = References.THIS
            .then(phrase("enters, choose a"))
            .then(anyOf(
                    phrase("color").<Effect>thenReturn(new Effect.ChooseColor(new Selection.You())),
                    phrase("creature type").thenReturn(new Effect.ChooseCreatureType(new Selection.You()))))
            .map(chosen -> new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()), new Replacement.DoAlso(List.of(chosen)), Uses.ALWAYS));

    /** Which creatures can block, after "can't be blocked": some, all but some, or no more than a number. */
    @Rule({"509.1b", "702.111b"})
    static final Parser<Blockers> BLOCKERS = Parser.<Blockers>anyOf(
            phrase("except by")
                    .then(Parser.<Blockers.Excepted>anyOf(
                            number().followedBy(phrase("or more creatures"))
                                    .map(minimum -> new Blockers.AtLeast(Amount.of(minimum))),
                            Nouns.PERMANENT.map(Blockers.Matching::new)))
                    .map(Blockers.Except::new),
            phrase("by")
                    .then(Parser.<Blockers>anyOf(
                            phrase("more than")
                                    .then(number())
                                    .followedBy(phrase("creatures", "creature"))
                                    .map(maximum -> new Blockers.MoreThan(Amount.of(maximum))),
                            Nouns.PERMANENT.map(Blockers.Matching::new))));

    /** What a second restriction of a sentence adds to the first ones. */
    @Rule("602.5")
    static final Parser<String> AND_NO_ABILITIES =
            string(",").then(phrase("and its activated abilities can't be activated"));

    /**
     * What this creature can only do if something is true, which is checked as if the creatures were already declared.
     * Only these conditions are read: "unless" and any other condition is a sentence that is not understood yet.
     */
    @Rule({"508.1c", "508.5", "509.1b"})
    static final Parser<Condition> UNLESS = phrase("unless")
            .then(anyOf(Conditions.GREATER_POWER_ALSO, Conditions.DEFENDER_CONTROLS))
            .map(Statics::unless);

    /** What follows "can't be": "blocked", and by what, or "countered", which is said of spells. */
    @Rule({"101.2", "509.1b"})
    static final Parser<Said> CANT_BE = Parser.<Said>anyOf(
            phrase("blocked")
                    .then(BLOCKERS.optional())
                    .map(by -> Said.combat(creatures -> by.<Continuous>map(
                                    blockers -> new Continuous.CantBeBlocked(creatures, blockers))
                            .orElseGet(() -> new Continuous.CantBeBlocked(creatures)))),
            phrase("countered").thenReturn(Said.ofSpells(Continuous.CantBeCountered::new)));

    /** What follows "can't block": nothing, what can't be blocked, a second restriction, or a condition. */
    @Rule({"509.1b", "509.1d"})
    static final Parser<Said> CANT_BLOCK = phrase("block")
            .then(Parser.<Said>anyOf(
                            phrase("or be blocked by")
                                    .then(Nouns.PERMANENT)
                                    .map(others -> Said.restrictions(creatures -> List.of(
                                            new Continuous.CantBeBlocked(others, new Blockers.Matching(creatures)),
                                            new Continuous.CantBeBlocked(creatures, new Blockers.Matching(others)))))
                                    .optionallyFollowedBy(AND_NO_ABILITIES, (said, _) -> said.withoutAbilities()),
                            UNLESS.map(unless ->
                                    Said.ofThis(List.of(new Continuous.CantBlock(ObjectFilter.self(), unless)))),
                            Nouns.PERMANENT.map(attackers -> Said.combat(blockers ->
                                    new Continuous.CantBeBlocked(attackers, new Blockers.Matching(blockers)))))
                    .orElse(Said.combat(Continuous.CantBlock::new)));

    /** What this creature can't do unless its controller pays, each time, as in "unless you pay {1} for each". */
    @Rule({"508.1h", "509.1d"})
    static final Parser<Said> UNLESS_YOU_PAY = phrase("unless you pay")
            .then(Costs.MANA_FOR_ITS_COUNTERS)
            .map(cost -> {
                var unpaid = unless(new Condition.Pays(new Selection.You(), cost.apply(new Selection.This())));
                return Said.ofThis(List.of(
                        new Continuous.CantAttack(ObjectFilter.self(), unpaid),
                        new Continuous.CantBlock(ObjectFilter.self(), unpaid)));
            });

    /** One sentence that forbids both attacking and blocking. */
    @Rule({"508.1c", "509.1b"})
    static final Said CANT_ATTACK_OR_BLOCK = Said.restrictions(
            creatures -> List.of(new Continuous.CantAttack(creatures), new Continuous.CantBlock(creatures)));

    /** What follows "can't attack": nothing, "or block", or a condition. */
    @Rule({"508.1c", "508.1h"})
    static final Parser<Said> CANT_ATTACK = phrase("attack")
            .then(Parser.<Said>anyOf(
                            phrase("or block")
                                    .then(Parser.<Said>anyOf(
                                                    UNLESS_YOU_PAY,
                                                    AND_NO_ABILITIES.thenReturn(
                                                            CANT_ATTACK_OR_BLOCK.withoutAbilities()))
                                            .orElse(CANT_ATTACK_OR_BLOCK)),
                            UNLESS.map(unless ->
                                    Said.ofThis(List.of(new Continuous.CantAttack(ObjectFilter.self(), unless)))))
                    .orElse(Said.combat(Continuous.CantAttack::new)));

    /** What follows "can": a permission that the rules do not give. */
    @Rule({"509.1a", "609.4", "702.3b"})
    static final Parser<Said> CAN = Parser.<Said>anyOf(
            phrase("attack as though")
                    .then(phrase("they", "it"))
                    .then(phrase("didn't have defender"))
                    .thenReturn(Said.rule(Continuous.AttackDespiteDefender::new)),
            phrase("block")
                    .then(Parser.<Quantity>anyOf(
                            phrase("an additional creature each combat").thenReturn(Amount.of(1)),
                            phrase("any number of creatures").thenReturn(new Quantity.AnyNumber())))
                    .map(additional -> Said.rule(blockers -> new Continuous.AdditionalBlocks(blockers, additional))));

    /** Whose untap step permanents don't untap during, after "doesn't" or "don't". */
    @Rule("502.3")
    static final Parser<Said> UNTAP_DURING = phrase("untap during")
            .then(Parser.<Selection.OfPlayers>anyOf(
                    phrase("their controllers' untap steps", "its controller's untap step")
                            .thenReturn(new Selection.ControllerOf(new Selection.Each.It())),
                    phrase("your untap step").thenReturn(new Selection.You())))
            .map(player -> Said.rule(affected -> new Continuous.DoesntUntap(
                    affected, new Condition.During(new TurnPeriod.Step(TurnPart.UNTAP), player))));

    /** What objects can't do, may do or must do. Each alternative begins with a verb of its own. */
    @Rule({"508.1c", "508.1d", "509.1b"})
    static final Parser<Said> RULE_OR_RESTRICTIONS = Parser.<Said>anyOf(
            phrase("can't").then(Parser.<Said>anyOf(phrase("be").then(CANT_BE), CANT_BLOCK, CANT_ATTACK)),
            phrase("can").then(CAN),
            phrase("attacks", "attack")
                    .then(phrase("each combat if able"))
                    .thenReturn(Said.combat(Continuous.MustAttack::new)),
            phrase("doesn't", "don't").then(UNTAP_DURING));

    /** A rule for objects that the words before describe, as in "and can't block". */
    static final Parser<Function<Selection.OfObjects, List<Continuous>>> RULE = RULE_OR_RESTRICTIONS
            .suchThat(
                    said -> said.kind() == Kind.RULE || said.kind() == Kind.COMBAT,
                    "one thing that these objects can or can't do")
            .map(Said::effects);

    static final Parser<Function<Selection.OfObjects, List<Continuous>>> AND_RULE =
            phrase("and").then(RULE);

    /** What follows a change of size: the abilities that the objects also have, and a rule for them. */
    static final Parser<More> AND_MORE = phrase("and")
            .then(Parser.<More>anyOf(
                    sequence(Changes.GAIN.then(Changes.ABILITIES), AND_RULE.optional(), More::new),
                    RULE.map(rule -> new More(List.of(), Optional.of(rule)))));

    /**
     * The change of size after "gets", which can count something for the objects that get it, and what "and" adds. A
     * size that counts what is attached to each object is not read together with abilities, and one that counts what
     * each object is like is not read together with anything.
     */
    @Rule({"301.5a", "613.4c"})
    static final Parser<Said> GETS = Changes.GET.then(sequence(
                    Changes.SIZE,
                    Amounts.FOR_EACH_OF_ITS.optional(),
                    AND_MORE.orElse(new More(List.of(), Optional.empty())),
                    Statics::gets)
            .suchThat(Optional::isPresent, "a size that is not counted for each object, or no abilities")
            .map(Optional::orElseThrow));

    /** What a permanent is besides its other types, as in "a 5/6 green Treefolk creature that's still a land". */
    @Rule({"205.1b", "613.1d"})
    static final Parser<List<Modification>> ANIMATION = Changes.CREATURE.followedBy(Nouns.STILL_A);

    /**
     * Permanents that are creatures besides their other types, each with a size of its own: "an artifact creature with
     * power and toughness each equal to its mana value".
     */
    @Rule({"205.1b", "608.2f", "613.4b"})
    static final Parser<Said> ANIMATION_OF_EACH = phrase(
                    "artifact creature with power and toughness each equal to its mana value")
            .thenReturn(Said.ofEach(changed -> List.of(new Continuous.Modify(
                    changed,
                    List.of(
                            new Modification.AddTypes(
                                    new TypeLine(Set.of(), Sets.set(CardType.ARTIFACT, CardType.CREATURE), Set.of())),
                            new Modification.SetPowerAndToughness(
                                    new Size.Each(new Amount.StatOf(Stat.MANA_VALUE, new Selection.Each.It()))))))));

    /** What objects are: of the color that was chosen, or of a basic land type and of no other. */
    @Rule({"105.3", "305.7", "607.2d"})
    static final Parser<List<Modification>> ARE = Parser.<Modification>anyOf(
                    phrase("the chosen color")
                            .thenReturn(new Modification.SetColors(Set.of(new ColorChoice.ChosenColor()))),
                    anyOf(
                                    phrase("Plains").thenReturn(LandType.PLAINS),
                                    phrase("Islands").thenReturn(LandType.ISLAND),
                                    phrase("Swamps").thenReturn(LandType.SWAMP),
                                    phrase("Mountains").thenReturn(LandType.MOUNTAIN),
                                    phrase("Forests").thenReturn(LandType.FOREST))
                            .map(type -> new Modification.SetBasicLandTypes(Set.of(type))))
            .map(List::of);

    @Rule("614.1d")
    static final Continuous ENTERS_TAPPED = new Continuous.Replace(
            EventPattern.enters(ObjectFilter.self()), new Replacement.EnterTapped(), Uses.ALWAYS);

    @Rule("614.1c")
    static final Parser<Continuous> ENTERS_WITH_COUNTERS = phrase("with")
            .then(sequence(
                    Amounts.COUNT,
                    Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on it")),
                    (amount, kind) -> new Continuous.Replace(
                            EventPattern.enters(ObjectFilter.self()),
                            new Replacement.EnterWithCounters(amount, kind),
                            Uses.ALWAYS)));

    /** What only this object can say about itself, after its description. */
    static final Parser<Said> ABOUT_THIS = Parser.<Continuous>anyOf(
                    phrase("enters").then(anyOf(phrase("tapped").thenReturn(ENTERS_TAPPED), ENTERS_WITH_COUNTERS)),
                    DEFINED_SIZE.map(size -> new Continuous.Modify(
                            new Selection.This(), List.of(new Modification.SetPowerAndToughness(size)))))
            .map(effect -> Said.ofThis(List.of(effect)));

    /**
     * What is said of objects after their description, up to the period. Each alternative begins with a verb of its
     * own, so that the verb tells which it is. A change can be followed by "and" and a rule for the same objects.
     */
    static final Parser<Said> PREDICATE = Parser.<Said>anyOf(
            RULE_OR_RESTRICTIONS,
            GETS,
            changed(Changes.GAIN_ONLY.then(Changes.ABILITIES)),
            // "An" comes before "artifact creature with power and toughness each equal to", which no other article
            // does.
            phrase("is")
                    .then(anyOf(
                            phrase("an").then(anyOf(changed(ANIMATION), ANIMATION_OF_EACH)),
                            phrase("a").then(changed(ANIMATION)))),
            changed(phrase("are").then(ARE)),
            ABOUT_THIS);

    /** A characteristic that an object has of another one. */
    @Rule({"205.3m", "208.1"})
    static final Parser<Characteristic> CHARACTERISTIC = anyOf(
            phrase("power").thenReturn(Characteristic.POWER),
            phrase("toughness").thenReturn(Characteristic.TOUGHNESS),
            phrase("creature types").thenReturn(Characteristic.CREATURE_TYPE));

    /**
     * What this object has of the last card of a kind that its abilities exiled, after "has". The sentence after it
     * says which subtype it keeps besides those.
     */
    @Rule({"205.1b", "607.2a", "613.1d", "613.4b"})
    static final Parser<Said> LIKE_LAST_EXILED = sequence(
            phrase("the").then(Lists.andList(CHARACTERISTIC)),
            phrase("of the last")
                    .then(Nouns.CARD)
                    .followedBy(phrase("exiled with it"))
                    .followedBy("."),
            phrase("It's still")
                    .then(Words.ARTICLE)
                    .then(Types.SUBTYPE)
                    .followedBy(".")
                    .optional(),
            (characteristics, cards, still) -> {
                var last = new Selection.LastExiled(new Objects(
                        Zone.EXILE, Nouns.allOf(List.of(cards, new Selection.ExiledWith(new Selection.This())))));
                var has = new Modification.HaveCharacteristics(characteristics, last);
                return Said.ofThis(List.of(new Continuous.Modify(
                        new Selection.This(),
                        Stream.<Modification>concat(
                                        Stream.of(has),
                                        still.stream().map(subtype -> new Modification.AddSubtypes(Set.of(subtype))))
                                .toList())));
            });

    /**
     * An ability in full, between quotes, that objects have. In it, "this creature" is the object that has it. Its own
     * period ends the sentence.
     */
    @Rule({"113.1a", "613.1f"})
    static final Parser<Said> QUOTED_ABILITY = Wording.quoted(anyOf(Activations.ACTIVATED, Activations.TRIGGERED))
            .map(ability -> Said.change(objects ->
                    List.of(new Continuous.Modify(objects, List.of(new Modification.GainAbility(ability))))));

    /** What objects have, after "has" or "have", with the period that ends the sentence. */
    static final Parser<Said> HAVE = Changes.HAVE.then(Parser.<Said>anyOf(
            QUOTED_ABILITY, LIKE_LAST_EXILED, changed(Changes.ABILITIES).followedBy(".")));

    /** One sentence about objects, after their description, with its period. */
    static final Parser<Said> ABOUT_OBJECTS = anyOf(HAVE, PREDICATE.followedBy("."));

    /** What is true of this creature in combat only while a condition is, which comes after it. */
    @Rule({"509.1b", "604.1"})
    static final Parser<Statement> WHILE = sequence(
            PREDICATE,
            Parser.<Optional<Condition>>anyOf(
                    string(".").thenReturn(Optional.empty()),
                    phrase("as long as")
                            .then(Conditions.CONDITION)
                            .followedBy(".")
                            .map(Optional::of)),
            Statement::new);

    /** One sentence about objects, or one that is only true as long as the condition at its end is. */
    static final Parser<Statement> ABOUT_OBJECTS_WHILE =
            anyOf(HAVE.map(said -> new Statement(said, Optional.empty())), WHILE);

    @Rule("101.2")
    static final Parser<Function<Selection.OfPlayers, Continuous>> CANT = phrase("can't")
            .then(Parser.<Function<Selection.OfPlayers, Continuous>>anyOf(
                    phrase("cast")
                            .then(Parser.<Spells>anyOf(
                                    phrase("more than")
                                            .then(Amounts.NUMBER)
                                            .followedBy(Nouns.SPELL_WORD)
                                            .followedBy(phrase("each turn"))
                                            .map(Spells.MoreThanEachTurn::new),
                                    Nouns.KIND_OF_SPELL.map(Spells.Matching::new)))
                            .map(spells -> players -> new Continuous.CantCast(players, spells)),
                    phrase("lose the game").thenReturn(Continuous.CantLose::new),
                    phrase("win the game").thenReturn(Continuous.CantWin::new)));

    /** More of what players can't do, in the same sentence: "and your opponents can't win the game". */
    @Rule({"104.2b", "104.3b"})
    static final Parser<List<Continuous>> MORE_RESULTS = Lists.andListTail(sequence(
            anyOf(
                    phrase("You").<Selection.OfPlayers>thenReturn(new Selection.You()),
                    phrase("your opponents").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
            CANT,
            (players, rule) -> rule.apply(players)));

    /** What the controller may do, after "You may". */
    @Rule({"305.2", "609.4b", "614.1c"})
    static final Parser<List<Continuous>> YOU_MAY = Parser.<List<Continuous>>anyOf(
            phrase("spend")
                    .then(Nouns.COLOR)
                    .followedBy(phrase("mana as though it were mana of any color to pay the activation costs of"))
                    .followedBy(References.THIS)
                    .followedBy(string("'s"))
                    .followedBy(phrase("abilities"))
                    .map(color -> List.of(new Continuous.SpendAsAnyColor(
                            new Selection.You(),
                            Set.of(ManaType.of(color)),
                            new ManaUse.ActivationCosts(ObjectFilter.self())))),
            lookAndPlay(
                    "cards exiled with", "you", new Selection.You(), new Selection.ExiledWith(new Selection.This())),
            phrase("play an additional land on each of your turns")
                    .thenReturn(List.of(new Continuous.AdditionalLandPlays(new Selection.You(), Amount.of(1)))),
            phrase("have")
                    .then(References.THIS)
                    .then(Parser.<Continuous>anyOf(
                            phrase("enter as a copy of any")
                                    .then(Nouns.PERMANENT)
                                    .map(Statics::entersAsCopy),
                            phrase("assign its combat damage as though it weren't blocked")
                                    .thenReturn(new Continuous.MayAssignAsUnblocked(ObjectFilter.self()))))
                    .map(List::of));

    /** What is true for the controller, after "You". */
    static final Parser<List<Continuous>> ABOUT_YOU = Parser.<List<Continuous>>anyOf(
            phrase("may").then(YOU_MAY),
            phrase("have")
                    .then(Parser.<Continuous>anyOf(
                            phrase("no maximum hand size")
                                    .thenReturn(new Continuous.RemoveMaximumHandSize(new Selection.You())),
                            phrase("shroud")
                                    .thenReturn(new Continuous.PlayersHave(
                                            new Selection.You(), KeywordAbility.Simple.SHROUD))))
                    .map(List::of),
            results(new Selection.You()),
            phrase("control").then(References.ATTACHED).map(Statics::control).map(List::of));

    /** What is true for each player, after "Each player". */
    static final Parser<List<Continuous>> ABOUT_EACH_PLAYER = Parser.<List<Continuous>>anyOf(
            phrase("may")
                    .then(lookAndPlay(
                            "cards they exiled with",
                            "they",
                            new Selection.EachPlayer(PlayerGroup.ALL),
                            new Selection.Every(new Objects(
                                    Zone.EXILE,
                                    new ObjectFilter.AllOf(List.of(
                                            new ObjectFilter.ExiledBy(new Selection.CurrentPlayer()),
                                            new Selection.ExiledWith(new Selection.This()))))))),
            results(new Selection.EachPlayer(PlayerGroup.ALL)));

    /** What all creatures must block if they are able to, after "All creatures". */
    @Rule("509.1c")
    static final Parser<Continuous> ABLE_TO_BLOCK = phrase("able to block")
            .then(anyOf(References.THIS.thenReturn(new Selection.This()), References.ATTACHED))
            .followedBy(phrase("do so"))
            .map(attacker -> new Continuous.MustBlock(ANY, ObjectFilter.among(attacker)));

    /** Whose turn it is, said of each object of a group: "its controller's turn". */
    @Rule("102.1")
    static final Parser<Condition> TURN_OF_EACH = phrase("its controller's turn")
            .thenReturn(new Condition.DuringTurnOf(new Selection.ControllerOf(new Selection.Each.It())));

    /** What follows "more to cast": what the cost is counted for, or when it does not apply. */
    @Rule({"601.2f", "608.2h"})
    static final Parser<BiFunction<Selection.OfObjects, ManaCost, Continuous>> MORE_TO_CAST = Parser.anyOf(
            phrase("for each")
                    .then(Nouns.PERMANENT)
                    .followedBy(phrase("its controller controls"))
                    .map(counted -> (spells, mana) -> new Continuous.CostMore(
                            spells,
                            new CostChange.ForEach(
                                    new Amount.Count(new Objects(
                                            Zone.BATTLEFIELD,
                                            Nouns.allOf(List.of(
                                                    counted,
                                                    new ObjectFilter.ControlledBy(
                                                            new Selection.ControllerOf(new Selection.Each.It())))))),
                                    mana))),
            phrase("except during")
                    .then(TURN_OF_EACH)
                    .map(turn -> (spells, mana) -> new Continuous.CostMore(spells, mana, unless(turn))));

    /** What each spell of a kind costs more, after the words that describe those spells. */
    @Rule("601.2f")
    static final Parser<Function<ObjectFilter, Continuous>> COSTS_MORE = sequence(
            phrase("costs").then(Symbols.MANA_COST).followedBy(phrase("more to cast")),
            MORE_TO_CAST.orElse(Continuous.CostMore::new),
            (mana, more) -> spells -> more.apply(
                    new Selection.Each(new Objects(Zone.STACK, Nouns.allOf(List.of(ObjectFilter.State.SPELL, spells)))),
                    mana));

    /** What the spell with the ability costs less, after "this spell". */
    @Rule("601.2f")
    static final Parser<Continuous> COSTS_LESS = phrase("costs")
            .then(Symbols.MANA_COST)
            .followedBy(phrase("less to cast"))
            .map(mana -> new Continuous.CostLess(new Selection.This(), mana));

    /**
     * What the equip costs of a player cost less, whichever Equipment they are paid for. This follows "Equip", which
     * the keyword ability also begins with.
     */
    @Rule({"118.7a", "602.2b", "702.6a"})
    static final Parser<Ability> EQUIP_COST = phrase("costs you pay cost")
            .then(Symbols.MANA_COST)
            .followedBy(phrase("less"))
            .followedBy(".")
            .map(mana -> always(new Continuous.EquipCostLess(new Selection.You(), mana)));

    /** A static ability that instants and sorceries can also have, after the spell that it is about. */
    @Rule({"113.6g", "701.6a"})
    static final Parser<Ability> CANT_BE_COUNTERED = phrase("can't be countered")
            .followedBy(".")
            .thenReturn(
                    new Ability.Static(new Condition.Always(), new Continuous.CantBeCountered(ObjectFilter.self())));

    @Rule({"602.5", "605.1a"})
    static final Parser<Continuous> CANT_BE_ACTIVATED = sequence(
            phrase("Activated abilities of").then(Nouns.PERMANENT).followedBy(phrase("can't be activated")),
            phrase("unless they're mana abilities")
                    .<ActivatedAbilities>thenReturn(
                            new ActivatedAbilities.Except(new ActivatedAbilities.ManaAbilities()))
                    .orElse(new ActivatedAbilities.Any()),
            Continuous.CantBeActivated::new);

    /**
     * A sentence that begins neither with the objects or the players that it is about, nor with "As" or "If", without
     * its period.
     */
    static final Parser<List<Continuous>> OTHER_EFFECT = Parser.<List<Continuous>>anyOf(
            phrase("You").then(ABOUT_YOU),
            phrase("you control")
                    .then(References.ATTACHED)
                    .map(Statics::control)
                    .map(List::of),
            phrase("your opponents").then(results(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
            Parser.<Continuous>anyOf(CANT_BE_ACTIVATED, MINIMUM_LIFE, REVEALED_HANDS)
                    .map(List::of));

    /** One sentence of effects, with the period that ends it, which an ability between quotes has of its own. */
    static final Parser<List<Continuous>> SENTENCE = anyOf(
            aboutSubject(
                            ABOUT_OBJECTS.map(said -> new Statement(said, Optional.empty())),
                            Parser.<Said>anyOf(
                                            ABOUT_OBJECTS,
                                            COSTS_LESS.followedBy(".").map(effect -> Said.ofThis(List.of(effect))))
                                    .map(said -> new Statement(said, Optional.empty())))
                    .map(Ability.Static::effects),
            phrase("As").then(CHOICE).map(List::of).followedBy("."),
            phrase("If").then(REPLACEMENT).map(List::of).followedBy("."),
            OTHER_EFFECT.followedBy("."));

    /** After a condition about this object, "it" is this object. */
    @Rule("201.5")
    static final Parser<Function<Condition, List<Continuous>>> ABOUT_IT = phrase("it")
            .then(ABOUT_OBJECTS)
            .suchThat(said -> canBeSaid(said.kind(), Subject.OBJECTS), "what these objects can be said to do")
            .map(said -> condition -> {
                if (!isAboutThis(condition)) {
                    throw new UnclearTextException("It is not clear what \"it\" is after " + condition);
                }
                return said.effects().apply(new Selection.This());
            });

    /** What is true as long as a condition is, after that condition and its comma. */
    @Rule("604.1")
    static final Parser<Function<Condition, List<Continuous>>> THEN =
            anyOf(ABOUT_IT, SENTENCE.map(effects -> _ -> effects));

    /** What is true as long as a condition is, after "As long as": the condition, and what is then true. */
    @Rule("604.1")
    static final Parser<Ability> CONDITIONAL = conditional(Conditions.CONDITION);

    /**
     * What "If" begins: a condition, and what is true as long as it is, or what is replaced. "You", "a" and "an" can
     * begin both, and are read once.
     */
    @Rule({"604.1", "614.1a"})
    static final Parser<Ability> IF = Parser.<Ability>anyOf(
            phrase("you")
                    .then(Parser.<Ability>anyOf(
                            conditional(Conditions.OF_YOU),
                            COIN_REPLACEMENT.followedBy(".").map(Statics::always))),
            phrase("a")
                    .then(Parser.<Ability>anyOf(
                            conditional(Conditions.CARD_EXILED_IS),
                            REPLACEMENT_OF_A.followedBy(".").map(Statics::always))),
            phrase("an")
                    .then(Parser.<Ability>anyOf(
                            phrase("opponent").then(conditional(Conditions.WAS_DEALT_DAMAGE)),
                            DAMAGE_REPLACEMENT.followedBy(".").map(Statics::always))),
            conditional(Parser.anyOf(Conditions.OF_NEITHER, References.THIS.then(Conditions.OF_THIS))));

    /**
     * A static ability. A sentence that begins like a condition, with "As" or "If", is read after that word, which is
     * then read once for both.
     */
    static final Parser<Ability> STATIC = Parser.<Ability>anyOf(
            aboutSubject(ABOUT_OBJECTS_WHILE, ABOUT_OBJECTS_WHILE),
            phrase("As")
                    .then(Parser.<Ability>anyOf(
                            phrase("long as").then(CONDITIONAL),
                            CHOICE.followedBy(".").map(Statics::always))),
            phrase("If").then(IF),
            OTHER_EFFECT.followedBy(".").map(effects -> new Ability.Static(new Condition.Always(), effects)));

    /** Which mana can be spent on the X of the spell that says so. */
    @Rule({"107.3a", "601.2h"})
    static final Parser<Ability> SPEND_ONLY = phrase("Spend only")
            .then(Nouns.COLOR)
            .followedBy(phrase("mana on X"))
            .followedBy(".")
            .map(color -> new Ability.Static(
                    new Condition.Always(), new Continuous.SpendOnly(Set.of(ManaType.of(color)), new ManaUse.X())));

    private Statics() {}

    private static boolean isAboutThis(Condition condition) {
        return switch (condition) {
            case Condition.IsEquipped(Selection.This _) -> true;
            case Condition.Matches(Selection.This _, var _) -> true;
            default -> false;
        };
    }

    private static Condition unless(Condition condition) {
        return new Condition.Unless(condition);
    }

    private static ObjectFilter filter(Selection.OfObjects objects) {
        return objects instanceof Selection.Every(var every) ? every.filter() : ObjectFilter.among(objects);
    }

    private static Ability.Static always(Continuous effect) {
        return new Ability.Static(new Condition.Always(), effect);
    }

    /**
     * A sentence about objects that it describes first, with its period. The word that the description begins with is
     * read once: "this" before what the object is, "all" before permanents, "each" before players, permanents or
     * spells, and nothing before permanents or spells. The noun says which of these a description is of, and the
     * sentence is then checked against it: only spells can't be countered.
     *
     * @param statement what is said of the objects
     * @param ofThisSpell what is said of the object with the ability when it is called "this spell"
     */
    @Rule({"109.2", "604.1"})
    private static Parser<Ability.Static> aboutSubject(Parser<Statement> statement, Parser<Statement> ofThisSpell) {
        Parser<Optional<Ability.Static>> ofThis =
                statement.map(said -> ability(Subject.THIS, new Selection.This(), said));
        return Parser.<Optional<Ability.Static>>anyOf(
                        string("~").then(ofThis),
                        opening("this")
                                .then(anyOf(
                                        Nouns.THIS_PERMANENT_KIND.then(ofThis),
                                        phrase("spell")
                                                .then(ofThisSpell)
                                                .map(said -> ability(Subject.THIS, new Selection.This(), said)))),
                        sequence(
                                References.ATTACHED,
                                statement,
                                (attached, said) -> ability(Subject.OBJECTS, attached, said)),
                        Words.ALL.then(sequence(
                                Nouns.PERMANENT,
                                Parser.<Function<ObjectFilter, Optional<Ability.Static>>>anyOf(
                                        statement.map(said ->
                                                permanents -> ability(Subject.OBJECTS, every(permanents), said)),
                                        ABLE_TO_BLOCK
                                                .followedBy(".")
                                                .map(lure -> creatures -> Optional.of(lure)
                                                        .filter(_ -> creatures.equals(CREATURES))
                                                        .map(Statics::always))),
                                (permanents, rest) -> rest.apply(permanents))),
                        opening("each")
                                .then(anyOf(
                                        phrase("player")
                                                .then(ABOUT_EACH_PLAYER)
                                                .followedBy(".")
                                                .map(effects -> Optional.of(
                                                        new Ability.Static(new Condition.Always(), effects))),
                                        sequence(
                                                Nouns.PERMANENT_OR_SPELL,
                                                Parser.<Function<Nouns.Group, Optional<Ability.Static>>>anyOf(
                                                        statement.map(said -> group -> Optional.of(group)
                                                                .filter(Statics::isOfPermanents)
                                                                .flatMap(permanents -> ability(
                                                                        Subject.EACH,
                                                                        every(permanents.filter()),
                                                                        said))),
                                                        COSTS_MORE
                                                                .followedBy(".")
                                                                .map(more -> group -> Optional.of(group)
                                                                        .filter(spells -> !isOfPermanents(spells))
                                                                        .map(spells ->
                                                                                always(more.apply(spells.filter()))))),
                                                (group, rest) -> rest.apply(group)))),
                        sequence(
                                Nouns.PERMANENT_OR_SPELL,
                                statement,
                                (group, said) -> isOfPermanents(group)
                                        ? ability(Subject.OBJECTS, every(group.filter()), said)
                                        : ability(Subject.SPELLS, spells(group.filter()), said)))
                .suchThat(Optional::isPresent, "what these objects can be said to do")
                .map(Optional::orElseThrow);
    }

    /** What is true as long as a condition is: the condition, its comma, and what is then true. */
    @Rule("604.1")
    private static Parser<Ability> conditional(Parser<Condition> condition) {
        return sequence(
                condition.followedBy(","), THEN, (holds, effects) -> new Ability.Static(holds, effects.apply(holds)));
    }

    private static boolean isOfPermanents(Nouns.Group group) {
        return group.described() == Nouns.Described.PERMANENTS;
    }

    private static Selection.OfObjects every(ObjectFilter permanents) {
        return new Selection.Every(new Objects(Zone.BATTLEFIELD, permanents));
    }

    /** Spells of a kind, as the objects that a sentence is about. */
    @Rule("109.2b")
    private static Selection.OfObjects spells(ObjectFilter spells) {
        return new Selection.Every(new Objects(Zone.STACK, spells));
    }

    /** Whether a sentence of a kind can be said of a subject. */
    private static boolean canBeSaid(Kind kind, Subject subject) {
        return switch (kind) {
            case COMBAT, RULE, RESTRICTIONS, CHANGE -> subject != Subject.SPELLS;
            case OF_THIS -> subject == Subject.THIS;
            case OF_SPELLS -> subject == Subject.THIS || subject == Subject.SPELLS;
            case OF_EACH -> subject == Subject.EACH;
        };
    }

    /**
     * Returns the ability that a sentence is, or nothing if it can't be said of its subject. Only what this creature
     * can't do or must do in combat can have its condition at the end.
     */
    @Rule("604.1")
    private static Optional<Ability.Static> ability(Subject subject, Selection.OfObjects objects, Statement statement) {
        var said = statement.said();
        if (!canBeSaid(said.kind(), subject)
                || (statement.condition().isPresent() && !(said.kind() == Kind.COMBAT && subject == Subject.THIS))) {
            return Optional.empty();
        }
        return Optional.of(new Ability.Static(
                statement.condition().orElse(new Condition.Always()),
                said.effects().apply(objects)));
    }

    private static Optional<Said> gets(
            Modification.AddPowerAndToughness size, Optional<Amounts.Counted> count, More more) {
        if (count.isPresent()) {
            var counted = count.get();
            var abilities = !more.abilities().isEmpty();
            if (counted.counting() == Amounts.Counting.FOR_ITS_OWN && abilities) {
                return Optional.empty();
            }
            if (counted.counting() == Amounts.Counting.FOR_EACH_ALIKE) {
                if (abilities || more.rule().isPresent()) {
                    return Optional.empty();
                }
                return Optional.of(Said.ofEach(changed -> List.of(new Continuous.Modify(
                        changed, List.of(Changes.forEach(size, counted.amount().apply(changed)))))));
            }
        }
        return Optional.of(Said.change(objects -> {
            var change = count.map(
                            counted -> Changes.forEach(size, counted.amount().apply(objects)))
                    .orElse(size);
            return more.after(
                    objects,
                    Stream.concat(Stream.of(change), more.abilities().stream()).toList());
        }));
    }

    /** A change, and the rule that "and" can add to it for the same objects. */
    private static Parser<Said> changed(Parser<List<Modification>> change) {
        return sequence(
                change,
                AND_RULE.optional(),
                (changes, rule) -> Said.change(objects -> new More(List.of(), rule).after(objects, changes)));
    }

    /**
     * Cards in exile that players may look at, and that they may play if the sentence goes on: to play lands and cast
     * spells from among cards is to play those cards.
     *
     * @param exiled the words for the cards: those that the abilities of this object exiled
     * @param pronoun the word that the rest of the sentence calls the players
     */
    @Rule({"406.3", "601.3", "607.2b", "701.18b", "701.20e"})
    private static Parser<List<Continuous>> lookAndPlay(
            String exiled, String pronoun, Selection.OfPlayers players, Selection.OfObjects cards) {
        return phrase("look at")
                .then(phrase("the").optional())
                .then(phrase(exiled))
                .then(References.THIS)
                .then(string(",")
                        .then(phrase("and"))
                        .then(phrase(pronoun))
                        .then(phrase("may play lands and cast spells from among those cards"))
                        .optional())
                .map(play -> play.isEmpty()
                        ? List.of(new Continuous.MayLookAt(players, cards))
                        : List.of(new Continuous.MayLookAt(players, cards), new Continuous.MayPlay(players, cards)));
    }

    /** What players can't do, and what the same sentence says that other players can't do. */
    @Rule({"101.2", "104.2b", "104.3b"})
    private static Parser<List<Continuous>> results(Selection.OfPlayers players) {
        return CANT.<List<Continuous>>map(rule -> List.of(rule.apply(players)))
                .optionallyFollowedBy(
                        MORE_RESULTS,
                        (first, more) ->
                                Stream.concat(first.stream(), more.stream()).toList());
    }

    @Rule("613.1b")
    private static Continuous control(Selection.OfObjects attached) {
        return new Continuous.Modify(attached, List.of(new Modification.ChangeController(new Selection.You())));
    }

    /** The controller may choose something for the permanent to enter as a copy of. */
    @Rule({"614.1c", "707.5"})
    private static Continuous entersAsCopy(ObjectFilter originals) {
        return new Continuous.Replace(
                EventPattern.enters(ObjectFilter.self()),
                new Replacement.May(
                        new Selection.You(),
                        new Replacement.EnterAsCopy(new Selection.Chosen(
                                new Selection.You(), Amount.of(1), new Objects(Zone.BATTLEFIELD, originals)))),
                Uses.ALWAYS);
    }

    /** A card that is revealed instead of drawn, and that any other player can pay life to put into a graveyard. */
    @Rule({"121.6", "614.1a"})
    private static Replacement revealedAndBought(Amount life) {
        var drawing = new Selection.FromEvent(EventRole.PLAYER);
        var card = new Selection.Revealed();
        var refusal = new Effect.If(
                new Condition.Pays(
                        new Selection.AnyOf(new Selection.Except(drawing)),
                        new Cost(List.of(new CostComponent.PayLife(life)))),
                List.of(new Effect.Move(card, new PlayerZone.Graveyard(new Selection.OwnerOf(card)))),
                List.of(new Effect.Draw(drawing, Amount.of(1))));
        return new Replacement.DoInstead(List.of(
                new Effect.Reveal(drawing, new Selection.Top(Amount.of(1), new PlayerZone.Library(drawing))), refusal));
    }

    /**
     * A card of an opponent that the player exiles instead of drawing. The player chooses the library by choosing one
     * of the top cards of the opponents' libraries.
     */
    @Rule({"121.6", "406.3", "608.2d", "614.1a"})
    private static Replacement exiledFromOpponent(Optional<Exiling> faceDown) {
        var drawing = new Selection.FromEvent(EventRole.PLAYER);
        var tops = new Selection.Top(Amount.of(1), new PlayerZone.Library(new Selection.OpponentsOf(drawing)));
        var exiling = Stream.concat(Stream.of(new Exiling.By(drawing)), faceDown.stream())
                .toList();
        return new Replacement.DoInstead(
                List.of(new Effect.Exile(new Selection.Chosen(drawing, Amount.of(1), tops), exiling)));
    }

    /**
     * Whether a sentence about objects says what they can't do or must do in combat, another rule for them, two
     * restrictions, a change, something that only the object with the ability says of itself, something that is only
     * said of spells, or a change that is different for each object of a group.
     */
    enum Kind {
        COMBAT,
        RULE,
        RESTRICTIONS,
        CHANGE,
        OF_THIS,
        OF_SPELLS,
        OF_EACH
    }

    /**
     * What a sentence is about: the object with the ability, other permanents, each permanent of a group on its own, or
     * spells.
     */
    enum Subject {
        THIS,
        OBJECTS,
        EACH,
        SPELLS
    }

    /**
     * What a sentence says of objects, after their description.
     *
     * @param kind which sentences it can be a part of
     * @param effects the effects, for the objects that the sentence is about
     */
    record Said(Kind kind, Function<Selection.OfObjects, List<Continuous>> effects) {
        static Said combat(Function<ObjectFilter, Continuous> rule) {
            return new Said(Kind.COMBAT, objects -> List.of(rule.apply(filter(objects))));
        }

        static Said rule(Function<ObjectFilter, Continuous> rule) {
            return new Said(Kind.RULE, objects -> List.of(rule.apply(filter(objects))));
        }

        static Said restrictions(Function<ObjectFilter, List<Continuous>> restrictions) {
            return new Said(Kind.RESTRICTIONS, objects -> restrictions.apply(filter(objects)));
        }

        static Said change(Function<Selection.OfObjects, List<Continuous>> change) {
            return new Said(Kind.CHANGE, change);
        }

        static Said ofThis(List<Continuous> effects) {
            return new Said(Kind.OF_THIS, _ -> effects);
        }

        static Said ofSpells(Function<ObjectFilter, Continuous> rule) {
            return new Said(Kind.OF_SPELLS, objects -> List.of(rule.apply(filter(objects))));
        }

        /** A change that is different for each object of a group, as what counts something for "it" is. */
        @Rule("608.2f")
        static Said ofEach(Function<Selection.OfObjects, List<Continuous>> change) {
            return new Said(Kind.OF_EACH, objects -> {
                if (!(objects instanceof Selection.Every(var group))) {
                    throw new IllegalStateException("Not a group: " + objects);
                }
                return change.apply(new Selection.Each(group));
            });
        }

        /** Adds that the activated abilities of the objects can't be activated. */
        @Rule("602.5")
        Said withoutAbilities() {
            return new Said(
                    kind,
                    objects -> Stream.concat(
                                    effects.apply(objects).stream(),
                                    Stream.of(new Continuous.CantBeActivated(
                                            filter(objects), new ActivatedAbilities.Any())))
                            .toList());
        }
    }

    /**
     * What follows a change in the same sentence.
     *
     * @param abilities the abilities that the objects also have
     * @param rule a rule for the same objects
     */
    record More(List<Modification> abilities, Optional<Function<Selection.OfObjects, List<Continuous>>> rule) {
        /** Returns the effects of the whole sentence, of which the changes are one. */
        List<Continuous> after(Selection.OfObjects objects, List<Modification> changes) {
            return Stream.concat(
                            Stream.of(new Continuous.Modify(objects, changes)),
                            rule.stream().flatMap(more -> more.apply(objects).stream()))
                    .toList();
        }
    }

    /**
     * A sentence about objects.
     *
     * @param said what it says of them
     * @param condition what must be true for it, if the sentence ends with "as long as"
     */
    record Statement(Said said, Optional<Condition> condition) {}
}
