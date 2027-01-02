package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.number;
import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.effect.ActivatedAbilities;
import be.imgn.mtg.oracle.effect.Blockers;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CostChange;
import be.imgn.mtg.oracle.effect.Destination;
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
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

/** The effects of static abilities. */
@Rule("113.3d")
final class Statics {
    static final ObjectFilter ANY = new ObjectFilter.Any();

    static final Parser<Selection.OfObjects> SUBJECT = Parser.anyOf(
            References.THIS.thenReturn(new Selection.This()),
            References.ATTACHED,
            anyOf(opening("all").then(Nouns.PERMANENT), opening("each").then(Nouns.PERMANENT), Nouns.PERMANENT)
                    .map(filter -> new Selection.Every(new Objects(Zone.BATTLEFIELD, filter))));

    /**
     * A change that is different for each object, as in "for each other creature that shares a creature type with it".
     */
    @Rule({"608.2f", "613.4c"})
    static final Parser<Continuous> CHANGE_OF_EACH = sequence(
            phrase("Each").then(Nouns.PERMANENT).followedBy(phrase("gets")),
            Changes.SIZE.followedBy(phrase("for each other")),
            Nouns.PERMANENT.followedBy(phrase("that shares at least one creature type with it")),
            (changed, size, others) -> {
                var count = new Amount.Count(new Objects(
                        Zone.BATTLEFIELD,
                        Nouns.allOf(List.of(
                                others,
                                new ObjectFilter.Other(new Selection.Each.It()),
                                new ObjectFilter.SharesWith(Characteristic.CREATURE_TYPE, new Selection.Each.It())))));
                return new Continuous.Modify(
                        new Selection.Each(new Objects(Zone.BATTLEFIELD, changed)),
                        List.of(Changes.forEach(size, count)));
            });

    /**
     * Permanents that are creatures besides their other types, each with a size of its own: "is an artifact creature
     * with power and toughness each equal to its mana value".
     */
    @Rule({"205.1b", "608.2f", "613.4b"})
    static final Parser<Continuous> ANIMATION_OF_EACH = phrase("Each")
            .then(Nouns.PERMANENT)
            .followedBy(phrase("is an artifact creature with power and toughness each equal to its mana value"))
            .map(changed -> new Continuous.Modify(
                    new Selection.Each(new Objects(Zone.BATTLEFIELD, changed)),
                    List.of(
                            new Modification.AddTypes(
                                    new TypeLine(Set.of(), Set.of(CardType.ARTIFACT, CardType.CREATURE), Set.of())),
                            new Modification.SetPowerAndToughness(
                                    new Size.Each(new Amount.StatOf(Stat.MANA_VALUE, new Selection.Each.It()))))));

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

    /** A draw that others can prevent by paying life. */
    @Rule({"121.6", "614.1a"})
    static final Parser<Continuous> DRAW_REPLACEMENT = phrase("If a player would draw a card, they reveal it instead")
            .then(string("."))
            .then(phrase("Then any other player may pay"))
            .then(Amounts.NUMBER)
            .followedBy(phrase("life"))
            .followedBy(".")
            .followedBy(phrase("If a player does, put that card into its owner's graveyard"))
            .followedBy(".")
            .followedBy(phrase("Otherwise, that player draws a card"))
            .map(life -> {
                var drawing = new Selection.FromEvent(EventRole.PLAYER);
                var card = new Selection.Revealed();
                var refusal = new Effect.If(
                        new Condition.Pays(
                                new Selection.AnyOf(new Selection.Except(drawing)),
                                new Cost(List.of(new CostComponent.PayLife(life)))),
                        List.of(new Effect.Move(card, new PlayerZone.Graveyard(new Selection.OwnerOf(card)))),
                        List.of(new Effect.Draw(drawing, Amount.of(1))));
                return new Continuous.Replace(
                        new EventPattern.CardDraw(new Selection.EachPlayer(PlayerGroup.ALL)),
                        new Replacement.DoInstead(List.of(
                                new Effect.Reveal(
                                        drawing, new Selection.Top(Amount.of(1), new PlayerZone.Library(drawing))),
                                refusal)),
                        Uses.ALWAYS);
            });

    /**
     * A card of an opponent that the player exiles instead of drawing. The player chooses the library by choosing one
     * of the top cards of the opponents' libraries.
     */
    @Rule({"121.6", "406.3", "608.2d", "614.1a"})
    static final Parser<Continuous> DRAW_FROM_OPPONENT = phrase("If a player would draw a card, that player exiles"
                    + " the top card of one of their opponents' libraries")
            .then(phrase("face down")
                    .<Exiling>thenReturn(new Exiling.FaceDown())
                    .optional())
            .followedBy(phrase("instead"))
            .map(faceDown -> {
                var drawing = new Selection.FromEvent(EventRole.PLAYER);
                var tops = new Selection.Top(Amount.of(1), new PlayerZone.Library(new Selection.OpponentsOf(drawing)));
                var exiling = Stream.concat(Stream.of(new Exiling.By(drawing)), faceDown.stream())
                        .toList();
                return new Continuous.Replace(
                        new EventPattern.CardDraw(new Selection.EachPlayer(PlayerGroup.ALL)),
                        new Replacement.DoInstead(List.of(new Effect.Move(
                                new Selection.Chosen(drawing, Amount.of(1), tops), new Destination.Exile(exiling)))),
                        Uses.ALWAYS);
            });

    /** The cards that the abilities of this object exiled, for "you", or for each player those that they exiled. */
    @Rule({"406.3", "607.2b"})
    static final Parser<Permitted> MAY_LOOK = anyOf(
            phrase("Each player may look at")
                    .then(phrase("the").optional())
                    .then(phrase("cards they exiled with"))
                    .then(References.THIS)
                    .thenReturn(new Permitted(
                            new Selection.EachPlayer(PlayerGroup.ALL),
                            new Selection.Every(new Objects(
                                    Zone.EXILE,
                                    new ObjectFilter.AllOf(List.of(
                                            new ObjectFilter.ExiledBy(new Selection.CurrentPlayer()),
                                            new Selection.ExiledWith(new Selection.This()))))),
                            "they")),
            phrase("You may look at")
                    .then(phrase("the").optional())
                    .then(phrase("cards exiled with"))
                    .then(References.THIS)
                    .thenReturn(
                            new Permitted(new Selection.You(), new Selection.ExiledWith(new Selection.This()), "you")));

    /**
     * Cards in exile that players may look at, and that they may play if the sentence goes on: to play lands and cast
     * spells from among cards is to play those cards.
     */
    @Rule({"406.3", "601.3", "701.18b", "701.20e"})
    static final Parser<List<Continuous>> LOOK_AND_PLAY = MAY_LOOK.flatMap(permitted -> string(",")
            .then(phrase("and"))
            .then(phrase(permitted.pronoun()))
            .then(phrase("may play lands and cast spells from among those cards"))
            .<List<Continuous>>thenReturn(List.of(
                    new Continuous.MayLookAt(permitted.players(), permitted.cards()),
                    new Continuous.MayPlay(permitted.players(), permitted.cards())))
            .orElse(List.of(new Continuous.MayLookAt(permitted.players(), permitted.cards()))));

    /** Coins that are flipped instead of one coin, some of which are ignored. */
    @Rule({"614.1a", "705.3"})
    static final Parser<Continuous> COIN_REPLACEMENT = sequence(
            phrase("If you would flip a coin")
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

    static final Parser<Function<Selection.OfObjects, Continuous>> CHANGES =
            Changes.CHANGES.map(changes -> objects -> new Continuous.Modify(objects, changes));

    /** A change that counts what is attached to each object that it changes. */
    @Rule({"301.5a", "613.4c"})
    static final Parser<Function<Selection.OfObjects, Continuous>> CHANGE_FOR_ITS_OWN = Changes.GETS_FOR_ITS_OWN.map(
            change -> objects -> new Continuous.Modify(objects, List.of(change.apply(objects))));

    /**
     * An ability in full, between quotes, that objects have. In it, "this creature" is the object that has it. Its own
     * period ends the sentence.
     */
    @Rule({"113.1a", "613.1f"})
    static final Parser<Function<Selection.OfObjects, Continuous>> QUOTED_ABILITY = phrase("has", "have")
            .then(string("\""))
            .then(anyOf(Activations.ACTIVATED, Activations.TRIGGERED))
            .followedBy("\"")
            .map(ability -> objects -> new Continuous.Modify(objects, List.of(new Modification.GainAbility(ability))));

    @Rule({"208.2a", "604.3"})
    static final Parser<Continuous> DEFINED_SIZE = string("'s")
            .then(Parser.<Size>anyOf(
                    phrase("power and toughness are each equal to")
                            .then(Amounts.THE_NUMBER_OF)
                            .map(Size.Each::new),
                    phrase("power is equal to")
                            .then(Amounts.THE_NUMBER_OF)
                            .followedBy(phrase("and its toughness is equal to that number plus 1"))
                            .map(number ->
                                    new Size.PowerAndToughness(number, new Amount.Sum(List.of(number, Amount.of(1))))),
                    phrase("power is equal to").then(Amounts.THE_NUMBER_OF).map(Size.Power::new)))
            .map(size ->
                    new Continuous.Modify(new Selection.This(), List.of(new Modification.SetPowerAndToughness(size))));

    /** What a permanent is besides its other types, as in "is a 5/6 green Treefolk creature that's still a land". */
    @Rule({"205.1b", "613.1d"})
    static final Parser<Function<Selection.OfObjects, Continuous>> ANIMATION = phrase("is a", "is an")
            .then(Changes.CREATURE)
            .followedBy(phrase("that's still a"))
            .followedBy(Nouns.TYPE)
            .map(changes -> objects -> new Continuous.Modify(objects, changes));

    @Rule({"105.3", "607.2d"})
    static final Parser<Function<Selection.OfObjects, Continuous>> CHOSEN_COLOR = phrase("are the chosen color")
            .thenReturn(objects -> new Continuous.Modify(
                    objects, List.of(new Modification.SetColors(Set.of(new ColorChoice.ChosenColor())))));

    @Rule({"607.2d", "614.12"})
    static final Parser<Continuous> CHOICE = phrase("As")
            .then(References.THIS)
            .then(phrase("enters, choose a"))
            .then(anyOf(
                    phrase("color").<Effect>thenReturn(new Effect.ChooseColor(new Selection.You())),
                    phrase("creature type").thenReturn(new Effect.ChooseCreatureType(new Selection.You()))))
            .map(chosen -> new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()), new Replacement.DoAlso(List.of(chosen)), Uses.ALWAYS));

    /** The controller may choose something for the permanent to enter as a copy of. */
    @Rule({"614.1c", "707.5"})
    static final Parser<Continuous> ENTERS_AS_COPY = phrase("You may have")
            .then(References.THIS)
            .then(phrase("enter as a copy of any"))
            .then(Nouns.PERMANENT)
            .map(originals -> new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()),
                    new Replacement.May(
                            new Selection.You(),
                            new Replacement.EnterAsCopy(new Selection.Chosen(
                                    new Selection.You(), Amount.of(1), new Objects(Zone.BATTLEFIELD, originals)))),
                    Uses.ALWAYS));

    @Rule("702.18a")
    static final Parser<Continuous> SHROUD = phrase("You have shroud")
            .thenReturn(new Continuous.PlayersHave(new Selection.You(), KeywordAbility.Simple.SHROUD));

    @Rule({"508.1c", "508.1d", "509.1b"})
    static final Parser<Function<ObjectFilter, Continuous>> COMBAT = Parser.<Function<ObjectFilter, Continuous>>anyOf(
            phrase("can't be blocked except by")
                    .then(Nouns.PERMANENT)
                    .map(blockers -> creatures -> new Continuous.CantBeBlocked(
                            creatures, new Blockers.Except(new Blockers.Matching(blockers)))),
            phrase("can't be blocked by")
                    .then(Nouns.PERMANENT)
                    .map(blockers ->
                            creatures -> new Continuous.CantBeBlocked(creatures, new Blockers.Matching(blockers))),
            phrase("can't be blocked").thenReturn(Continuous.CantBeBlocked::new),
            phrase("can't block")
                    .then(Nouns.PERMANENT)
                    .map(attackers ->
                            blockers -> new Continuous.CantBeBlocked(attackers, new Blockers.Matching(blockers))),
            phrase("can't block").thenReturn(Continuous.CantBlock::new),
            phrase("can't attack").thenReturn(Continuous.CantAttack::new),
            phrase("attacks each combat if able", "attack each combat if able").thenReturn(Continuous.MustAttack::new));

    /** What a creature can only do under a condition, which is checked as if the creatures were already declared. */
    @Rule({"508.1c", "508.5", "509.1b"})
    static final Parser<Continuous> COMBAT_WITH_EXCEPTION = Parser.<Continuous>anyOf(
            phrase("can't attack unless a creature with greater power also attacks")
                    .thenReturn(new Continuous.CantAttack(
                            ObjectFilter.self(), unless(withGreaterPower(ObjectFilter.State.ATTACKING)))),
            phrase("can't block unless a creature with greater power also blocks")
                    .thenReturn(new Continuous.CantBlock(
                            ObjectFilter.self(), unless(withGreaterPower(ObjectFilter.State.BLOCKING)))),
            phrase(
                            "can't attack unless defending player controls an",
                            "can't attack unless defending player controls a")
                    .then(Nouns.PERMANENT)
                    .map(filter -> new Continuous.CantAttack(
                            ObjectFilter.self(),
                            unless(exists(filter, new ObjectFilter.ControlledBy(new Selection.DefendingPlayer()))))));

    static final Parser<Function<ObjectFilter, Continuous>> BLOCKING = Parser.<Function<ObjectFilter, Continuous>>anyOf(
            phrase("can't be blocked except by")
                    .then(number())
                    .followedBy(phrase("or more creatures"))
                    .map(minimum -> attackers -> new Continuous.CantBeBlocked(
                            attackers, new Blockers.Except(new Blockers.AtLeast(Amount.of(minimum))))),
            phrase("can't be blocked by more than")
                    .then(number())
                    .followedBy(phrase("creatures", "creature"))
                    .map(maximum -> attackers ->
                            new Continuous.CantBeBlocked(attackers, new Blockers.MoreThan(Amount.of(maximum)))),
            phrase("can block an additional creature each combat")
                    .thenReturn(blockers -> new Continuous.AdditionalBlocks(blockers, Amount.of(1))),
            phrase("can block any number of creatures")
                    .thenReturn(blockers -> new Continuous.AdditionalBlocks(blockers, new Quantity.AnyNumber())));

    @Rule("509.1c")
    static final Parser<Continuous> LURE = phrase("All creatures able to block")
            .then(anyOf(References.THIS.thenReturn(new Selection.This()), References.ATTACHED))
            .followedBy(phrase("do so"))
            .map(attacker -> new Continuous.MustBlock(ANY, ObjectFilter.among(attacker)));

    @Rule({"609.4", "702.3b"})
    static final Parser<Function<ObjectFilter, Continuous>> DESPITE_DEFENDER = phrase(
                    "can attack as though they didn't have defender", "can attack as though it didn't have defender")
            .thenReturn(Continuous.AttackDespiteDefender::new);

    @Rule({"510.1b", "609.4"})
    static final Parser<Continuous> AS_UNBLOCKED = phrase("You may have")
            .then(References.THIS)
            .then(phrase("assign its combat damage as though it weren't blocked"))
            .thenReturn(new Continuous.MayAssignAsUnblocked(ObjectFilter.self()));

    /** Whose turn it is, said of each object of a group: "its controller's turn". */
    @Rule("102.1")
    static final Parser<Condition> TURN_OF_EACH = phrase("its controller's turn")
            .thenReturn(new Condition.DuringTurnOf(new Selection.ControllerOf(new Selection.Each.It())));

    @Rule("601.2f")
    static final Parser<Continuous> SPELL_COST = Parser.<Continuous>anyOf(
            sequence(
                    phrase("Each").then(Nouns.KIND_OF_SPELL).followedBy(phrase("costs")),
                    Symbols.MANA_COST.followedBy(phrase("more to cast for each")),
                    Nouns.PERMANENT.followedBy(phrase("its controller controls")),
                    (spells, mana, counted) -> new Continuous.CostMore(
                            new Selection.Each(
                                    new Objects(Zone.STACK, Nouns.allOf(List.of(ObjectFilter.State.SPELL, spells)))),
                            new CostChange.ForEach(
                                    new Amount.Count(new Objects(
                                            Zone.BATTLEFIELD,
                                            Nouns.allOf(List.of(
                                                    counted,
                                                    new ObjectFilter.ControlledBy(
                                                            new Selection.ControllerOf(new Selection.Each.It())))))),
                                    mana))),
            phrase("this spell costs")
                    .then(Symbols.MANA_COST)
                    .followedBy(phrase("less to cast"))
                    .map(mana -> new Continuous.CostLess(new Selection.This(), mana)),
            sequence(
                    phrase("Each spell costs").then(Symbols.MANA_COST).followedBy(phrase("more to cast")),
                    phrase("except during")
                            .then(TURN_OF_EACH)
                            .map(Statics::unless)
                            .orElse(new Condition.Always()),
                    (mana, when) -> new Continuous.CostMore(
                            new Selection.Each(new Objects(Zone.STACK, ObjectFilter.State.SPELL)), mana, when)));

    /** What the equip costs of a player cost less, whichever Equipment they are paid for. */
    @Rule({"118.7a", "602.2b", "702.6a"})
    static final Parser<Continuous> EQUIP_COST = phrase("Equip costs you pay cost")
            .then(Symbols.MANA_COST)
            .followedBy(phrase("less"))
            .map(mana -> new Continuous.EquipCostLess(new Selection.You(), mana));

    @Rule("613.1b")
    static final Parser<Continuous> CONTROL = opening("you control")
            .then(References.ATTACHED)
            .map(attached ->
                    new Continuous.Modify(attached, List.of(new Modification.ChangeController(new Selection.You()))));

    @Rule("614.1d")
    static final Parser<Continuous> ENTERS_TAPPED = phrase("enters tapped")
            .thenReturn(new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()), new Replacement.EnterTapped(), Uses.ALWAYS));

    @Rule("614.1c")
    static final Parser<Continuous> ENTERS_WITH_COUNTERS = phrase("enters with")
            .then(sequence(
                    anyOf(phrase("a").thenReturn(Amount.of(1)), Amounts.NUMBER),
                    Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on it")),
                    (amount, kind) -> new Continuous.Replace(
                            EventPattern.enters(ObjectFilter.self()),
                            new Replacement.EnterWithCounters(amount, kind),
                            Uses.ALWAYS)));

    @Rule("305.2")
    static final Parser<Continuous> LAND_PLAYS = phrase("You may play an additional land on each of your turns")
            .thenReturn(new Continuous.AdditionalLandPlays(new Selection.You(), Amount.of(1)));

    @Rule("402.2")
    static final Parser<Continuous> HAND_SIZE = phrase("You have no maximum hand size")
            .thenReturn(new Continuous.RemoveMaximumHandSize(new Selection.You()));

    @Rule("502.3")
    static final Parser<Function<ObjectFilter, Continuous>> UNTAPPING = Parser.<Selection.OfPlayers>anyOf(
                    phrase(
                                    "don't untap during their controllers' untap steps",
                                    "doesn't untap during its controller's untap step")
                            .thenReturn(new Selection.ControllerOf(new Selection.Each.It())),
                    phrase("doesn't untap during your untap step").thenReturn(new Selection.You()))
            .map(player -> affected -> new Continuous.DoesntUntap(
                    affected, new Condition.During(new TurnPeriod.Step(TurnPart.UNTAP), player)));

    @Rule({"101.2", "109.2b"})
    static final Parser<Continuous> COUNTERING =
            Nouns.KIND_OF_SPELL.followedBy(phrase("can't be countered")).map(Continuous.CantBeCountered::new);

    /** A static ability that instants and sorceries can also have. */
    @Rule({"113.6g", "701.6a"})
    static final Parser<Ability> THIS_CANT_BE_COUNTERED = References.THIS
            .followedBy(phrase("can't be countered"))
            .followedBy(".")
            .thenReturn(
                    new Ability.Static(new Condition.Always(), new Continuous.CantBeCountered(ObjectFilter.self())));

    /** What happens to damage that a source would deal, after the words that name the source. */
    @Rule({"614.1a", "615.1a"})
    static final Parser<Function<ObjectFilter, Continuous>> DAMAGE_TO =
            Parser.<Function<ObjectFilter, Continuous>>anyOf(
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
                                    Uses.ALWAYS)));

    static final Parser<Continuous> DAMAGE_REPLACEMENT = sequence(
            phrase("If")
                    .then(anyOf(
                            phrase("a source").thenReturn(ANY),
                            phrase("a", "an").then(Nouns.PERMANENT))),
            phrase("would deal damage to").then(DAMAGE_TO),
            (sources, replacement) -> replacement.apply(sources));

    @Rule("305.7")
    static final Parser<Function<Selection.OfObjects, Continuous>> LAND_TYPES = phrase("are")
            .then(anyOf(
                    phrase("Plains").thenReturn(LandType.PLAINS),
                    phrase("Islands").thenReturn(LandType.ISLAND),
                    phrase("Swamps").thenReturn(LandType.SWAMP),
                    phrase("Mountains").thenReturn(LandType.MOUNTAIN),
                    phrase("Forests").thenReturn(LandType.FOREST)))
            .map(type ->
                    lands -> new Continuous.Modify(lands, List.of(new Modification.SetBasicLandTypes(Set.of(type)))));

    /** One sentence that forbids both attacking and blocking, or both blocking and being blocked. */
    @Rule({"508.1c", "509.1b"})
    static final Parser<Function<ObjectFilter, List<Continuous>>> TWO_RESTRICTIONS =
            Parser.<Function<ObjectFilter, List<Continuous>>>anyOf(
                    phrase("can't attack or block")
                            .thenReturn(creatures ->
                                    List.of(new Continuous.CantAttack(creatures), new Continuous.CantBlock(creatures))),
                    phrase("can't block or be blocked by")
                            .then(Nouns.PERMANENT)
                            .map(others -> creatures -> List.of(
                                    new Continuous.CantBeBlocked(others, new Blockers.Matching(creatures)),
                                    new Continuous.CantBeBlocked(creatures, new Blockers.Matching(others)))));

    /** What this creature can only do if its controller pays, each time, as in "unless you pay {1} for each". */
    @Rule({"508.1h", "509.1d"})
    static final Parser<List<Continuous>> COSTLY_COMBAT = phrase("can't attack or block unless you pay")
            .then(Costs.MANA_FOR_ITS_COUNTERS)
            .map(cost -> {
                var unpaid = unless(new Condition.Pays(new Selection.You(), cost.apply(new Selection.This())));
                return List.of(
                        new Continuous.CantAttack(ObjectFilter.self(), unpaid),
                        new Continuous.CantBlock(ObjectFilter.self(), unpaid));
            });

    /** What only this object can say about itself, after its description. */
    static final Parser<Continuous> ABOUT_THIS = anyOf(
            ENTERS_TAPPED,
            ENTERS_WITH_COUNTERS,
            DEFINED_SIZE,
            phrase("can't be countered").thenReturn(new Continuous.CantBeCountered(ObjectFilter.self())),
            COMBAT_WITH_EXCEPTION);

    /** What objects can't do, or must do. */
    static final Parser<Function<ObjectFilter, Continuous>> RULE =
            Parser.<Function<ObjectFilter, Continuous>>anyOf(UNTAPPING, DESPITE_DEFENDER, BLOCKING, COMBAT);

    /** What is true for objects, after their description. A change can be followed by "and" and a rule for them. */
    static final Parser<Function<Selection.OfObjects, List<Continuous>>> ABOUT_OBJECTS = Parser.anyOf(
            TWO_RESTRICTIONS
                    .<Function<Selection.OfObjects, List<Continuous>>>map(
                            restrictions -> objects -> restrictions.apply(filter(objects)))
                    .optionallyFollowedBy(
                            string(",").then(phrase("and its activated abilities can't be activated")),
                            (restrictions, _) -> objects -> Stream.concat(
                                            restrictions.apply(objects).stream(),
                                            Stream.of(new Continuous.CantBeActivated(
                                                    filter(objects), new ActivatedAbilities.Any())))
                                    .toList()),
            Parser.<Function<Selection.OfObjects, Continuous>>anyOf(
                            ANIMATION, CHOSEN_COLOR, CHANGE_FOR_ITS_OWN, CHANGES, LAND_TYPES)
                    .<Function<Selection.OfObjects, List<Continuous>>>map(
                            change -> objects -> List.of(change.apply(objects)))
                    .optionallyFollowedBy(
                            phrase("and").then(RULE),
                            (change, rule) -> objects -> Stream.concat(
                                            change.apply(objects).stream(), Stream.of(rule.apply(filter(objects))))
                                    .toList()),
            RULE.map(effect -> objects -> List.of(effect.apply(filter(objects)))));

    @Rule({"101.2", "601.3"})
    static final Parser<Continuous> CANT_CAST = sequence(
            anyOf(
                    phrase("You").<Selection.OfPlayers>thenReturn(new Selection.You()),
                    phrase("Each player").thenReturn(new Selection.EachPlayer(PlayerGroup.ALL))),
            phrase("can't cast")
                    .then(Parser.<Spells>anyOf(
                            phrase("more than")
                                    .then(Amounts.NUMBER)
                                    .followedBy(phrase("spell each turn", "spells each turn"))
                                    .map(Spells.MoreThanEachTurn::new),
                            Nouns.KIND_OF_SPELL.map(Spells.Matching::new))),
            Continuous.CantCast::new);

    /** Whether players can lose or win the game: "You can't lose the game and your opponents can't win the game". */
    @Rule({"101.2", "104.2b", "104.3b"})
    static final Parser<Continuous> RESULT = sequence(
            anyOf(
                    phrase("You").<Selection.OfPlayers>thenReturn(new Selection.You()),
                    phrase("your opponents").thenReturn(new Selection.EachPlayer(PlayerGroup.OPPONENTS))),
            Parser.<Function<Selection.OfPlayers, Continuous>>anyOf(
                    phrase("can't lose the game").thenReturn(Continuous.CantLose::new),
                    phrase("can't win the game").thenReturn(Continuous.CantWin::new)),
            (players, rule) -> rule.apply(players));

    static final Parser<List<Continuous>> RESULTS = Lists.andList(RESULT);

    @Rule({"602.5", "605.1a"})
    static final Parser<Continuous> CANT_BE_ACTIVATED = sequence(
            phrase("Activated abilities of").then(Nouns.PERMANENT).followedBy(phrase("can't be activated")),
            phrase("unless they're mana abilities")
                    .<ActivatedAbilities>thenReturn(
                            new ActivatedAbilities.Except(new ActivatedAbilities.ManaAbilities()))
                    .orElse(new ActivatedAbilities.Any()),
            Continuous.CantBeActivated::new);

    static final Parser<Continuous> OTHER_EFFECT = anyOf(
            CANT_CAST,
            CANT_BE_ACTIVATED,
            LAND_PLAYS,
            HAND_SIZE,
            DAMAGE_REPLACEMENT,
            CONTROL,
            CHOICE,
            ENTERS_AS_COPY,
            SHROUD,
            MINIMUM_LIFE,
            DRAW_REPLACEMENT,
            DRAW_FROM_OPPONENT,
            COIN_REPLACEMENT,
            REVEALED_HANDS,
            CHANGE_OF_EACH,
            ANIMATION_OF_EACH,
            COUNTERING,
            LURE,
            AS_UNBLOCKED,
            SPELL_COST,
            EQUIP_COST);

    /** A characteristic that an object has of another one. */
    @Rule({"205.3m", "208.1"})
    static final Parser<Characteristic> CHARACTERISTIC = anyOf(
            phrase("power").thenReturn(Characteristic.POWER),
            phrase("toughness").thenReturn(Characteristic.TOUGHNESS),
            phrase("creature types").thenReturn(Characteristic.CREATURE_TYPE));

    /**
     * What this object has of the last card of a kind that its abilities exiled. The sentence after it says which
     * subtype it keeps besides those.
     */
    @Rule({"205.1b", "607.2a", "613.1d", "613.4b"})
    static final Parser<List<Continuous>> LIKE_LAST_EXILED = sequence(
            References.THIS.then(phrase("has the")).then(Lists.andList(CHARACTERISTIC)),
            phrase("of the last")
                    .then(Nouns.CARD)
                    .followedBy(phrase("exiled with it"))
                    .followedBy("."),
            phrase("It's still an", "It's still a")
                    .then(Types.SUBTYPE)
                    .followedBy(".")
                    .optional(),
            (characteristics, cards, still) -> {
                var last = new Selection.LastExiled(new Objects(
                        Zone.EXILE, Nouns.allOf(List.of(cards, new Selection.ExiledWith(new Selection.This())))));
                var has = new Modification.HaveCharacteristics(characteristics, last);
                return List.of(new Continuous.Modify(
                        new Selection.This(),
                        Stream.<Modification>concat(
                                        Stream.of(has),
                                        still.stream().map(subtype -> new Modification.AddSubtypes(Set.of(subtype))))
                                .toList()));
            });

    /** One sentence of effects, with the period that ends it, which an ability between quotes has of its own. */
    static final Parser<List<Continuous>> SENTENCE = anyOf(
            LIKE_LAST_EXILED,
            LOOK_AND_PLAY.followedBy("."),
            References.THIS.then(ABOUT_THIS).map(List::of).followedBy("."),
            References.THIS.then(COSTLY_COMBAT).followedBy("."),
            sequence(
                    SUBJECT,
                    anyOf(
                            QUOTED_ABILITY.map(effect -> objects -> List.of(effect.apply(objects))),
                            ABOUT_OBJECTS.followedBy(".")),
                    (objects, effects) -> effects.apply(objects)),
            RESULTS.followedBy("."),
            OTHER_EFFECT.map(List::of).followedBy("."));

    /** After a condition about this object, "it" is this object. */
    @Rule("201.5")
    static final Parser<Function<Condition, List<Continuous>>> ABOUT_IT = phrase("it")
            .then(ABOUT_OBJECTS)
            .followedBy(".")
            .map(effects -> condition -> {
                if (!isAboutThis(condition)) {
                    throw new UnclearTextException("It is not clear what \"it\" is after " + condition);
                }
                return effects.apply(new Selection.This());
            });

    /** What is true of this creature in combat only while a condition is, which comes after it. */
    @Rule({"509.1b", "604.1"})
    static final Parser<Ability> WHILE = sequence(
                    References.THIS.then(COMBAT), phrase("as long as").then(Conditions.CONDITION), (rule, condition) ->
                            (Ability) new Ability.Static(condition, rule.apply(ObjectFilter.self())))
            .followedBy(".");

    /** Mana of a color that its controller may spend as mana of any color on the abilities of this object. */
    @Rule({"602.1a", "609.4b"})
    static final Parser<Ability> SPEND_AS_ANY_COLOR = phrase("You may spend")
            .then(Nouns.COLOR)
            .followedBy(phrase("mana as though it were mana of any color to pay the activation costs of"))
            .followedBy(References.THIS)
            .followedBy(string("'s"))
            .followedBy(phrase("abilities"))
            .followedBy(".")
            .map(color -> new Ability.Static(
                    new Condition.Always(),
                    new Continuous.SpendAsAnyColor(
                            new Selection.You(),
                            Set.of(ManaType.of(color)),
                            new ManaUse.ActivationCosts(ObjectFilter.self()))));

    static final Parser<Ability> STATIC = Parser.<Ability>anyOf(
            WHILE,
            SPEND_AS_ANY_COLOR,
            sequence(
                    phrase("As long as", "If").then(Conditions.CONDITION).followedBy(","),
                    anyOf(ABOUT_IT, SENTENCE.map(effects -> _ -> effects)),
                    (condition, effects) -> new Ability.Static(condition, effects.apply(condition))),
            SENTENCE.map(effects -> new Ability.Static(new Condition.Always(), effects)));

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

    private static Condition withGreaterPower(ObjectFilter role) {
        var greater = new ObjectFilter.WithStat(
                Stat.POWER, Comparison.GREATER, new Amount.StatOf(Stat.POWER, new Selection.This()));
        return exists(new ObjectFilter.OfType(CardType.CREATURE), role, greater);
    }

    private static Condition exists(ObjectFilter... filters) {
        var objects = new Objects(Zone.BATTLEFIELD, Nouns.allOf(List.of(filters)));
        return new Condition.Exists(objects);
    }

    private static ObjectFilter filter(Selection.OfObjects objects) {
        return objects instanceof Selection.Every(var every) ? every.filter() : ObjectFilter.among(objects);
    }

    /** Who may do something with which cards, and the word that the rest of the sentence calls them. */
    record Permitted(Selection.OfPlayers players, Selection.OfObjects cards, String pronoun) {}
}
