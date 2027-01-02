package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CreatedToken;
import be.imgn.mtg.oracle.effect.Damage;
import be.imgn.mtg.oracle.effect.Destination;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Exiling;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Skipped;
import be.imgn.mtg.oracle.effect.SpellPayment;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.Period;
import be.imgn.mtg.oracle.event.Phase;
import be.imgn.mtg.oracle.event.PhaseReference;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.event.TurnPeriod;
import be.imgn.mtg.oracle.event.TurnPeriodChoice;
import be.imgn.mtg.oracle.event.TurnReference;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.Discarded;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Sacrificable;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import be.imgn.mtg.oracle.value.Duration;
import be.imgn.mtg.oracle.value.Extreme;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Size;
import be.imgn.mtg.oracle.value.Stat;
import be.imgn.mtg.oracle.value.WordKind;
import com.google.common.labs.parse.Parser;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/** What spells and abilities do as they resolve. */
@Rule("608.2c")
final class Clauses {
    /** Whether a permanent enters tapped, after "the battlefield". */
    @Rule("110.5b")
    static final Parser<Destination>.OrEmpty TAPPED_OR_NOT =
            phrase("tapped").thenReturn(CardClauses.TAPPED).orElse(new Destination.Battlefield());

    /** Where "return" moves objects, which depends on those objects when the text names their owner. */
    static final Parser<Function<Selection.OfObjects, Destination>> TO = phrase("to")
            .then(Parser.<Function<Selection.OfObjects, Destination>>anyOf(
                    phrase("its owner's hand").thenReturn(moved -> new PlayerZone.Hand(ownerOf(moved))),
                    phrase("their")
                            .then(phrase("owners' hands", "owner's hand"))
                            .thenReturn(moved -> new PlayerZone.Hand(new Selection.OwnerOf(moved))),
                    phrase("your hand").thenReturn(_ -> new PlayerZone.Hand(new Selection.You())),
                    phrase("the battlefield").then(CardClauses.ENTERING).map(destination -> _ -> destination)));

    /** What "return" moves: this card from a graveyard, or objects that the text describes. */
    @Rule("400.7")
    static final Parser<Phrase<Effect>> RETURNED = Parser.anyOf(
            phrase("this card from your graveyard").then(TO).map(destination -> {
                var card = new Selection.In(new PlayerZone.Graveyard(new Selection.You()), new Selection.This());
                return Phrase.of(new Effect.Move(card, destination.apply(card)));
            }),
            sequence(
                    anyOf(References.OTHER_TARGET, References.OBJECTS),
                    TO,
                    (objects, destination) -> objects.<Effect>map(moved -> move(moved, destination))));

    /** What "exile" moves, with what is attached to it if the text says so. */
    @Rule("406.1")
    static final Parser<Phrase<Effect>> EXILED = Parser.anyOf(
            phrase("them").thenReturn(scope -> new Effect.Exile(scope.them())),
            sequence(
                    anyOf(References.OBJECTS, References.CHOSEN),
                    phrase("and all")
                            .then(Nouns.PERMANENT)
                            .followedBy(phrase("attached to it"))
                            .optional(),
                    (objects, attached) -> objects.map(moved -> new Effect.Exile(
                            attached.map(filter -> withAttached(moved, filter)).orElse(moved)))));

    static final Parser<Phrase<Effect>> MOVES =
            Parser.anyOf(opening("return").then(RETURNED), opening("exile").then(EXILED));

    /** Attaching and unattaching Auras and Equipment. */
    @Rule({"701.3a", "701.3d"})
    static final Parser<Phrase<Effect>> ATTACHMENT = Parser.anyOf(
            sequence(
                    opening("attach").then(References.OBJECTS).followedBy(phrase("to")),
                    References.OBJECTS,
                    (objects, to) -> scope -> {
                        var attached = objects.in(scope);
                        return new Effect.Attach(attached, to.in(scope));
                    }),
            sequence(
                    opening("unattach all").then(Nouns.PERMANENT).followedBy(phrase("from")),
                    References.TARGET_OBJECT,
                    (filter, from) -> from.map(object -> new Effect.Unattach(attachedTo(object, filter)))));

    /** Whose library, when the text names the owner of what is moved. */
    @Rule("400.3")
    static final Parser<Function<Selection.OfObjects, Selection.OfPlayers>> OWNERS_LIBRARY = Parser.anyOf(
            phrase("its owner's library").thenReturn(Clauses::ownerOf),
            phrase("their").then(phrase("owners' libraries", "owner's library")).thenReturn(Selection.OwnerOf::new));

    /** Where "put" moves objects. */
    @Rule({"110.5b", "401.4"})
    static final Parser<Function<Selection.OfObjects, Destination>> PUT_WHERE = Parser.anyOf(
            phrase("onto the battlefield").then(TAPPED_OR_NOT).map(destination -> _ -> destination),
            phrase("on")
                    .then(Parser.<Function<Selection.OfObjects, Destination>>anyOf(
                            phrase("the bottom of")
                                    .then(Parser.<Function<Selection.OfObjects, Destination>>anyOf(
                                            phrase("your library")
                                                    .thenReturn(_ -> new Destination.OnBottom(
                                                            new PlayerZone.Library(new Selection.You()))),
                                            phrase("its owner's library")
                                                    .thenReturn(moved -> new Destination.OnBottom(
                                                            new PlayerZone.Library(ownerOf(moved)))))),
                            phrase("top of")
                                    .then(OWNERS_LIBRARY)
                                    .map(owner -> moved ->
                                            new Destination.OnTop(new PlayerZone.Library(owner.apply(moved)))))));

    static final Parser<Phrase<Effect>> PUT = sequence(
            opening("put").then(anyOf(References.CHOSEN, References.TARGET_OBJECT)),
            PUT_WHERE,
            (objects, destination) -> objects.map(moved -> move(moved, destination)));

    /** Tapping objects, or tapping or untapping them as the controller chooses. */
    @Rule({"608.2d", "701.26a"})
    static final Parser<Phrase<Effect>> TAP = sequence(
            opening("tap").then(phrase("or untap").optional()),
            References.OBJECTS,
            (untap, objects) -> objects.map(tapped -> untap.isEmpty()
                    ? new Effect.Tap(tapped)
                    : new Effect.ChooseOne(
                            new Selection.You(),
                            List.of(List.of(new Effect.Tap(tapped)), List.of(new Effect.Untap(tapped))))));

    /** Destroying objects, or the two that the words before named. */
    @Rule("701.8a")
    static final Parser<Phrase<Effect>> DESTROY = opening("destroy")
            .then(anyOf(
                    phrase("both creatures").thenReturn(scope -> new Effect.Destroy(scope.both())),
                    References.OBJECTS.map(objects -> objects.map(Effect.Destroy::new))));

    /** Tokens that the text describes, after the words that say how many. */
    @Rule({"111.3", "111.4", "701.7a"})
    static final Parser<Function<Phrase<Amount>, Phrase<List<Effect>>>> TOKENS = sequence(
            TokenTexts.CREATURE,
            string(",").then(phrase("where X is")).then(Amounts.THE_NUMBER_OF).optional(),
            (token, x) -> amount -> scope -> {
                scope.mentionCreated();
                return whereX(new Effect.CreateTokens(new Selection.You(), amount.in(scope), token), x);
            });

    /** A token that has the copiable values of another object, which the next sentence can call "that card". */
    @Rule({"707.2", "701.7a"})
    static final Parser<Phrase<List<Effect>>> TOKEN_COPY = phrase("token that's a copy of")
            .then(References.OBJECTS)
            .map(objects -> scope -> {
                var original = objects.in(scope);
                scope.mention(original);
                return List.of(
                        new Effect.CreateTokens(new Selection.You(), Amount.of(1), new CreatedToken.CopyOf(original)));
            });

    /** Creating tokens: a copy of an object, or tokens that the text describes. "A" can begin both. */
    @Rule("701.7a")
    static final Parser<Phrase<List<Effect>>> CREATE = opening("create")
            .then(anyOf(
                    phrase("a").then(anyOf(TOKEN_COPY, TOKENS.map(tokens -> tokens.apply(Phrase.of(Amount.of(1)))))),
                    sequence(
                            Parser.<Phrase<Amount>>anyOf(
                                    phrase("an").thenReturn(Phrase.of(Amount.of(1))),
                                    phrase("that many").thenReturn(Scope::thatMany),
                                    Amounts.NUMBER.map(Phrase::of)),
                            TOKENS,
                            (amount, tokens) -> tokens.apply(amount))));

    /** The value that the text gives to the X of a cost. */
    @Rule("107.3c")
    static final Parser<Phrase<Effect>> X_IS = sequence(
            opening("X is the").then(Amounts.STAT).followedBy(phrase("of")),
            References.OBJECTS,
            (stat, objects) -> objects.map(measured -> new Effect.XIs(new Amount.StatOf(stat, measured))));

    /** A copy of a card, which later words call "the copy". */
    @Rule("707.12")
    static final Parser<Phrase<List<Effect>>> COPY_CARD = opening("copy")
            .then(anyOf(
                    References.EXILED.map(Phrase::of),
                    phrase("the other").<Phrase<Selection.OfObjects>>thenReturn(Scope::theOther)))
            .map(card -> scope -> {
                var copied = card.in(scope);
                scope.mention(new Selection.TheCopy());
                return List.of(new Effect.Copy(copied));
            });

    /** Casting the copy that the words before made, while the ability resolves. */
    @Rule({"118.9", "608.2g", "707.12"})
    static final Parser<Phrase<Effect>> CAST_COPY = sequence(
            opening("cast the copy"),
            phrase("without paying its mana cost")
                    .thenReturn(SpellPayment.WITHOUT_MANA_COST)
                    .orElse(SpellPayment.ITS_COSTS),
            (_, payment) -> scope -> new Effect.Cast(new Selection.You(), scope.copy(), payment));

    @Rule({"701.19a", "701.19b"})
    static final Parser<Phrase<Effect>> REGENERATE = onObjects("regenerate", Effect.Regenerate::new);

    /** What X is, after the sentence that uses it. */
    @Rule({"107.3", "608.2k"})
    static final Parser<Amount> WHERE_X = string(",")
            .then(phrase("where X is the sacrificed"))
            .then(anyOf(phrase("artifact's"), phrase("creature's"), phrase("land's"), phrase("permanent's")))
            .then(phrase("mana value"))
            .thenReturn(new Amount.StatOf(Stat.MANA_VALUE, new Selection.Sacrificed()));

    /** What follows the verb "put" when counters are put on objects. "That many" is the number of the event. */
    @Rule({"122.6", "608.2h"})
    static final Parser<Phrase<Effect>> COUNTERS_ON = sequence(
            Parser.anyOf(
                    phrase("a").thenReturn(Amount.of(1)),
                    phrase("that many").thenReturn(new Amount.EventAmount()),
                    Amounts.NUMBER),
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on")),
            References.OBJECTS,
            WHERE_X.optional(),
            (amount, kind, objects, x) -> objects.map(on -> new Effect.PutCounters(on, defined(amount, x), kind)));

    @Rule("122.6")
    static final Parser<Phrase<Effect>> PUT_COUNTERS = opening("put").then(COUNTERS_ON);

    /** Putting a counter on an object, or removing one of that kind from it, as the controller chooses. */
    @Rule({"122.6", "608.2d"})
    static final Parser<Phrase<Effect>> COUNTERS = PUT_COUNTERS.optionallyFollowedBy(
            phrase("or remove one from it"), (put, _) -> put.map(Clauses::orRemoveOne));

    /** Counters that are distributed among targets, of which each gets at least one. */
    @Rule({"122.6", "601.2d"})
    static final Parser<Phrase<Effect>> DISTRIBUTE = sequence(
            opening("distribute").then(Amounts.NUMBER),
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("among")),
            References.TARGET_OBJECT,
            (total, kind, targets) ->
                    targets.map(among -> new Effect.DistributeCounters(total, kind, (Selection.Subject) among)));

    /** The counters that are removed and what they are removed from, after the words that say how many. */
    @Rule("122.1")
    static final Parser<Function<Removed, Phrase<Effect>>> COUNTERS_FROM = sequence(
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("from")),
            anyOf(References.OBJECTS, phrase("them").<Phrase<Selection.OfObjects>>thenReturn(Scope::them)),
            (kind, objects) -> amount -> objects.map(from -> new Effect.RemoveCounters(from, amount, kind)));

    /** The counters that the condition of the ability is about, all removed: "remove all of them from it". */
    @Rule({"122.1", "608.2c"})
    static final Parser<Phrase<Effect>> THEM_FROM = phrase("of them from")
            .then(References.OBJECTS)
            .map(objects -> scope -> {
                var from = objects.in(scope);
                scope.count(new Amount.RemovedCounters());
                return new Effect.RemoveCounters(from, new Removed.All(), scope.counters());
            });

    @Rule("122.1")
    static final Parser<Phrase<Effect>> REMOVE_COUNTERS = opening("remove")
            .then(anyOf(
                    phrase("all")
                            .then(anyOf(THEM_FROM, COUNTERS_FROM.map(counters -> counters.apply(new Removed.All())))),
                    sequence(
                            Parser.<Removed>anyOf(phrase("a").thenReturn(Amount.of(1)), Amounts.NUMBER),
                            COUNTERS_FROM,
                            (amount, counters) -> counters.apply(amount))));

    /** What X is in a change, after the sentence that uses it. */
    @Rule("107.3")
    static final Parser<Amount> X_OF_THIS = string(",")
            .then(phrase("where X is"))
            .then(References.THIS)
            .then(string("'s"))
            .then(Amounts.STAT)
            .map(stat -> new Amount.StatOf(stat, new Selection.This()));

    /** The abilities that the size comes with, after it: "and gains flying". */
    static final Parser<List<Modification>> AND_GAINS = phrase("and").then(Changes.GAINS);

    /** What a change of size counts and comes with, before the words that say how long it lasts. */
    @Rule("613.4c")
    static final Parser<Function<Modification.AddPowerAndToughness, List<Modification>>> MORE_THAN_SIZE = Parser.anyOf(
            sequence(
                    Amounts.FOR_EACH,
                    AND_GAINS.orElse(List.of()),
                    (count, abilities) -> size -> with(Changes.forEach(size, count), abilities)),
            AND_GAINS.map(abilities -> size -> with(size, abilities)));

    /** What follows a change of size for this turn. The size can be counted before or after "until end of turn". */
    @Rule({"611.2a", "613.4c"})
    static final Parser<Function<Modification.AddPowerAndToughness, List<Modification>>> SIZE_THIS_TURN = Parser.anyOf(
            Words.UNTIL_END_OF_TURN.then(Parser.<Function<Modification.AddPowerAndToughness, List<Modification>>>anyOf(
                            Amounts.FOR_EACH.map(count -> size -> List.of(Changes.forEach(size, count))),
                            X_OF_THIS.map(x -> size -> defined(List.of(size), Optional.of(x))))
                    .orElse(List::of)),
            sequence(
                    MORE_THAN_SIZE,
                    Words.UNTIL_END_OF_TURN.then(X_OF_THIS.optional()),
                    (more, x) -> size -> defined(more.apply(size), x)));

    /** A change of size for this turn, and what comes with it. */
    @Rule("611.2a")
    static final Parser<List<Modification>> GETS_THIS_TURN =
            Changes.GET.then(sequence(Changes.SIZE, SIZE_THIS_TURN, (size, rest) -> rest.apply(size)));

    /** Abilities for this turn, after the verb. */
    @Rule({"611.2a", "613.1f"})
    static final Parser<List<Modification>> ABILITIES_THIS_TURN =
            sequence(Changes.ABILITIES.followedBy(Words.UNTIL_END_OF_TURN), X_OF_THIS.optional(), Clauses::defined);

    @Rule("611.2")
    static final Parser<Function<Selection.OfObjects, Effect>> CHANGE =
            Parser.anyOf(GETS_THIS_TURN, Changes.GAIN.then(ABILITIES_THIS_TURN)).map(Clauses::thisTurn);

    /** What the creatures of a player must do this turn, whichever creatures these are by then. */
    @Rule({"508.1d", "611.2c"})
    static final Parser<Function<ObjectFilter, Phrase<Effect>>> MUST_ATTACK = References.TARGET_PLAYERS
            .followedBy(phrase("controls attack this turn if able"))
            .map(players -> filter -> players.map(controller -> new Effect.Apply(
                    new Continuous.MustAttack(Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(controller)))),
                    Duration.Fixed.UNTIL_END_OF_TURN)));

    /** Permanents don't untap during the next untap step of a player. No duration is stated. */
    @Rule({"502.3", "611.2a"})
    static final Parser<Function<ObjectFilter, Phrase<Effect>>> DONT_UNTAP = phrase("don't untap during")
            .then(References.TARGET_PLAYERS)
            .followedBy("'s")
            .followedBy(phrase("next untap step"))
            .map(players -> filter -> players.map(player -> new Effect.Apply(
                    new Continuous.DoesntUntap(
                            filter, new Condition.DuringNext(new TurnPeriod.Step(TurnPart.UNTAP), player)),
                    new Duration.None())));

    /** A group that is described without "all", as in "Creatures you control get +1/+1 until end of turn". */
    static final Parser<Phrase<Effect>> GROUP_CHANGE = sequence(
            Nouns.PERMANENT,
            Parser.<Function<ObjectFilter, Phrase<Effect>>>anyOf(
                    CHANGE.map(change -> filter ->
                            Phrase.of(change.apply(new Selection.Every(new Objects(Zone.BATTLEFIELD, filter))))),
                    MUST_ATTACK,
                    DONT_UNTAP),
            (filter, rest) -> rest.apply(filter));

    /** The creature that a permanent becomes while it keeps its other types, after "becomes". */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<List<Modification>> STILL_CREATURE = Words.ARTICLE
            .then(Changes.CREATURE)
            .followedBy(phrase("that's still a"))
            .followedBy(Nouns.TYPE);

    /** What a permanent becomes when it becomes a creature and keeps its other types. */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<List<Modification>> BECOMES = phrase("becomes").then(STILL_CREATURE);

    /** A permanent becomes a creature for this turn: "Until end of turn, target land becomes a 3/3 creature". */
    @Rule("611.2a")
    static final Parser<Phrase<List<Effect>>> BECOMES_THIS_TURN = sequence(
            References.OBJECTS,
            BECOMES,
            (objects, changes) -> objects.map(changed -> List.of(
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN))));

    /** Control of a permanent for this turn, and what it gains for as long: "and it gains haste" is one effect. */
    @Rule({"611.2a", "613.1b", "613.1f"})
    static final Parser<Phrase<List<Effect>>> CONTROL_THIS_TURN = sequence(
            phrase("you gain control of").then(References.OBJECTS),
            phrase("and it").then(Changes.GAINS).optional(),
            (objects, abilities) -> objects.map(gained -> List.of(new Effect.Apply(
                    new Continuous.Modify(
                            gained,
                            Stream.concat(
                                            Stream.<Modification>of(
                                                    new Modification.ChangeController(new Selection.You())),
                                            abilities.stream().flatMap(List::stream))
                                    .toList()),
                    Duration.Fixed.UNTIL_END_OF_TURN))));

    /** What lasts for this turn, when the sentence begins with the duration. */
    @Rule("611.2a")
    static final Parser<Phrase<List<Effect>>> THIS_TURN =
            opening("until end of turn").followedBy(",").then(anyOf(BECOMES_THIS_TURN, CONTROL_THIS_TURN));

    /** Control of a player during the next turn that the player takes. */
    @Rule({"724.1", "724.1b"})
    static final Parser<Phrase<Effect>> CONTROL_PLAYER = References.YOU
            .then(phrase("control"))
            .then(References.TARGET_PLAYERS)
            .followedBy(phrase("during"))
            .followedBy(phrase("that player's next turn", "their next turn"))
            .map(players -> players.map(controlled -> new Effect.ControlPlayer(
                    new Selection.You(), controlled, new TurnReference.NextTurnOf(controlled))));

    /** Creatures that must block a creature this turn, whichever creatures these are by then. */
    @Rule({"509.1c", "611.2c"})
    static final Parser<Phrase<Effect>> MUST_BLOCK = opening("all creatures able to block")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("this turn do so"))
            .map(objects -> objects.map(attacker -> new Effect.Apply(
                    new Continuous.MustBlock(new ObjectFilter.Any(), ObjectFilter.among(attacker)),
                    Duration.Fixed.UNTIL_END_OF_TURN)));

    /** What happens to a spell instead, when the sentence before counters it. */
    @Rule({"608.2c", "614.1a", "701.6a"})
    static final Parser<String> EXILE_INSTEAD = phrase(
                    "If that spell is countered this way, exile it instead of putting it into its owner's graveyard")
            .followedBy(".");

    @Rule("305.2")
    static final Parser<Phrase<Effect>> LAND_PLAYS = opening("you may play")
            .then(Parser.anyOf(
                    phrase("an additional land").thenReturn(Amount.of(1)),
                    phrase("up to").then(Amounts.NUMBER).followedBy(phrase("additional lands"))))
            .followedBy(Words.THIS_TURN)
            .map(amount -> Phrase.of(new Effect.Apply(
                    new Continuous.AdditionalLandPlays(new Selection.You(), amount),
                    Duration.Fixed.UNTIL_END_OF_TURN)));

    static final Parser<Function<Selection.OfObjects, Effect>> CANT_BLOCK = phrase("can't block")
            .followedBy(Words.THIS_TURN)
            .thenReturn(blockers -> new Effect.Apply(
                    new Continuous.CantBlock(ObjectFilter.among(blockers)), Duration.Fixed.UNTIL_END_OF_TURN));

    /** A land is of a basic land type, and of no other, for as long as it has a counter of a kind on it. */
    @Rule({"305.6", "305.7", "611.2b"})
    static final Parser<Function<Selection.OfObjects, Effect>> IS_LAND_TYPE = sequence(
            phrase("is")
                    .then(Words.ARTICLE)
                    .then(anyOf(
                            phrase("Plains").thenReturn(LandType.PLAINS),
                            phrase("Island").thenReturn(LandType.ISLAND),
                            phrase("Swamp").thenReturn(LandType.SWAMP),
                            phrase("Mountain").thenReturn(LandType.MOUNTAIN),
                            phrase("Forest").thenReturn(LandType.FOREST))),
            phrase("for as long as it has")
                    .then(Words.ARTICLE)
                    .then(Counters.KIND)
                    .followedBy(Counters.WORD)
                    .followedBy(phrase("on it")),
            (type, kind) -> land -> new Effect.Apply(
                    new Continuous.Modify(land, List.of(new Modification.SetBasicLandTypes(Set.of(type)))),
                    new Duration.AsLongAs(new Condition.Matches(land, new ObjectFilter.WithCounter(kind)))));

    @Rule({"118.12a", "701.6a"})
    static final Parser<Phrase<Effect>> COUNTER_SPELL = sequence(
            opening("counter").then(References.OBJECTS),
            phrase("unless its controller pays").then(Costs.MANA).optional(),
            (objects, cost) -> objects.map(spell -> {
                var counter = new Effect.Counter(spell);
                return cost.<Effect>map(price -> unless(new Selection.ControllerOf(spell), price, List.of(counter)))
                        .orElse(counter);
            }));

    /** A step or phase that a card names to skip it. */
    @Rule({"500.1", "505.1"})
    static final Parser<TurnPeriod> STEP_OR_PHASE = Parser.<TurnPeriod>anyOf(
            phrase("draw step").thenReturn(new TurnPeriod.Step(TurnPart.DRAW)),
            phrase("main phase").thenReturn(new TurnPeriod.MainPhase()),
            phrase("combat phase").thenReturn(new TurnPeriod.Phase(Phase.COMBAT)));

    /** What is shuffled, after the verb: a library, also with the hand and graveyard, or nothing more. */
    @Rule({"701.24a", "701.24c"})
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>>.OrEmpty SHUFFLED =
            Parser.<Function<Selection.OfPlayers, Phrase<Effect>>>anyOf(
                            phrase("their")
                                    .then(Parser.<Function<Selection.OfPlayers, Phrase<Effect>>>anyOf(
                                            phrase("hand and graveyard into their library")
                                                    .thenReturn(
                                                            players -> Phrase.of(handAndGraveyardIntoLibrary(players))),
                                            phrase("library")
                                                    .thenReturn(players -> Phrase.of(new Effect.Shuffle(players))))),
                            phrase("your library").thenReturn(players -> Phrase.of(new Effect.Shuffle(players))))
                    .orElse(players -> Phrase.of(new Effect.Shuffle(players)));

    /** What "you" do, or what the controller is told to do, as in "draw a card". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> YOUR_ACTION =
            playerAction(Words::opening, Map.of());

    /** What other players discard besides a number of cards, after "discards". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> DISCARDS = Parser.anyOf(
            CardClauses.FOUND.map(cards -> players -> cards.map(discarded -> new Effect.Discard(players, discarded))),
            phrase("all cards of that color")
                    .thenReturn(players -> Phrase.of(new Effect.Discard(
                            players, inHand(players, new ObjectFilter.OfColor(new ColorChoice.ChosenColor()))))));

    /** What other players reveal, after "reveals". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> REVEALS = Parser.anyOf(
            phrase("the top card of their library").thenReturn(players -> scope -> {
                scope.mention(new Selection.Revealed());
                return new Effect.Reveal(players, new Selection.Top(Amount.of(1), new PlayerZone.Library(players)));
            }),
            phrase("cards from the top of their library until they reveal")
                    .then(CardClauses.UNTIL_CARD)
                    .map(card -> players -> scope -> CardClauses.revealUntil(card)
                            .apply(CardClauses.once(players, scope))
                            .in(scope)),
            phrase("their hand").thenReturn(players -> scope -> revealHand(players, scope)));

    /** What other players put somewhere, after "puts": counters on objects, or a card on their library. */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> PUTS = Parser.anyOf(
            COUNTERS_ON.map(counters -> _ -> counters),
            phrase("a")
                    .then(Nouns.CARD)
                    .followedBy(phrase("from their hand on top of their library"))
                    .map(cards -> players -> Phrase.of(new Effect.Move(
                            new Selection.Chosen(
                                    players, Amount.of(1), new Objects(new PlayerZone.Hand(players), cards)),
                            new Destination.OnTop(new PlayerZone.Library(players))))));

    /** What other players gain besides life, after "gains". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> GAINS_CONTROL = phrase("control of")
            .then(References.OBJECTS)
            .map(objects -> players -> objects.map(gained -> new Effect.Apply(
                    new Continuous.Modify(gained, List.of(new Modification.ChangeController(players))),
                    Duration.Fixed.INDEFINITE)));

    /** What another player does, as in "draws a card". It needs a subject, because it is never about the controller. */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> THEIR_ACTION = Parser.anyOf(
            playerAction(
                    verb -> phrase(verb + "s"), Map.of("discard", DISCARDS, "reveal", REVEALS, "gain", GAINS_CONTROL)),
            phrase("puts").then(PUTS),
            phrase("exiles a")
                    .then(Nouns.CARD)
                    .followedBy(phrase("from their graveyard"))
                    .map(cards -> players -> Phrase.of(new Effect.Exile(
                            new Selection.Chosen(
                                    players, Amount.of(1), new Objects(new PlayerZone.Graveyard(players), cards)),
                            List.of(new Exiling.By(players))))),
            CardClauses.GUESSES,
            phrase("chooses")
                    .then(Lists.orList(STEP_OR_PHASE))
                    .map(options -> players -> Phrase.of(new Effect.ChooseStepOrPhase(players, options))),
            phrase("skips")
                    .then(Parser.<Skipped>anyOf(
                            phrase("their next").then(STEP_OR_PHASE).map(Skipped.Next::new),
                            phrase("each instance of the chosen step or phase this turn")
                                    .thenReturn(new Skipped.EachThisTurn(new TurnPeriodChoice.ChosenStepOrPhase()))))
                    .map(skipped -> players -> Phrase.of(new Effect.Skip(players, skipped))));

    /** What damage is dealt to. */
    @Rule("120.1")
    static final Parser<Phrase<Selection>> DAMAGE_TO = phrase("damage to").then(References.RECIPIENT);

    @Rule("120.1")
    static final Parser<Phrase<Damage.To>> PORTION = sequence(
            Amounts.NUMBER, DAMAGE_TO, (amount, recipient) -> recipient.map(dealtTo -> new Damage.To(amount, dealtTo)));

    /** More groups that are dealt the same damage. What comes after "and" can also begin another clause. */
    static final Parser<Phrase<Selection>> OTHER_RECIPIENT = Parser.<Phrase<Selection>>anyOf(
                    References.EVERY.map(objects -> objects.map(all -> all)),
                    References.PLAYERS.map(players -> players.map(all -> all)))
            .notFollowedBy(anyOf(THEIR_ACTION, YOUR_ACTION, Changes.VERB), "the rest of another clause");

    /** More damage after the first portion: another portion, or other recipients of the same damage. */
    @Rule("120.1")
    static final Parser<UnaryOperator<Phrase<List<Damage.To>>>> AND_DAMAGE = phrase("and")
            .then(Parser.<UnaryOperator<Phrase<List<Damage.To>>>>anyOf(
                    PORTION.map(other -> first -> concat(List.of(first, other.map(List::of)))),
                    OTHER_RECIPIENT.map(other -> first -> alsoTo(first, other))));

    /** What a number of damage is dealt to: targets among which it is divided, or the recipients that are named. */
    @Rule({"120.1", "601.2d"})
    static final Parser<Function<Amount, Function<Phrase<Selection.OfObjects>, Phrase<Effect>>>> DEALT = phrase(
                    "damage")
            .then(Parser.anyOf(
                    phrase("divided as you choose among any number of targets")
                            .thenReturn(total -> source -> scope -> new Effect.DealDamage(
                                    source.in(scope),
                                    new Damage.Divided(
                                            total,
                                            scope.target(new Target(
                                                    new Quantity.AnyNumber(), new TargetKind.AnyTarget()))))),
                    sequence(
                            phrase("to").then(References.RECIPIENT),
                            AND_DAMAGE.orElse(first -> first),
                            (recipient, more) -> amount -> source -> scope -> {
                                Phrase<List<Damage.To>> first =
                                        recipient.map(dealtTo -> List.of(new Damage.To(amount, dealtTo)));
                                return new Effect.DealDamage(
                                        source.in(scope),
                                        damage(more.apply(first).in(scope)));
                            })));

    /** An amount of damage that the text computes, after "equal to", for the source that deals the damage. */
    @Rule({"120.1", "608.2h"})
    static final Parser<BiFunction<Selection.OfObjects, Scope, Amount>> COMPUTED = Parser.anyOf(
            phrase("the")
                    .then(Parser.<BiFunction<Selection.OfObjects, Scope, Amount>>anyOf(
                            phrase("number of")
                                    .then(Nouns.CARD)
                                    .followedBy(phrase("revealed this way"))
                                    .map(cards -> (_, scope) -> new Amount.Count(scope.amongRevealed(cards))),
                            Amounts.OF_SACRIFICED.map(amount -> (_, _) -> amount))),
            phrase("its").then(Amounts.STAT).map(stat -> (dealer, _) -> new Amount.StatOf(stat, dealer)),
            phrase("that creature's")
                    .then(Amounts.STAT)
                    .map(stat -> (_, scope) -> new Amount.StatOf(stat, scope.thatOne())));

    /** Damage whose amount is computed, before or after what it is dealt to. */
    @Rule("120.1")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<Effect>>> COMPUTED_DAMAGE = phrase("damage")
            .then(Parser.anyOf(
                    sequence(
                            phrase("equal to").then(COMPUTED).followedBy(phrase("to")),
                            References.RECIPIENT,
                            (amount, recipient) -> source -> scope -> {
                                var dealer = source.in(scope);
                                var dealt = amount.apply(dealer, scope);
                                return new Effect.DealDamage(dealer, dealt, recipient.in(scope));
                            }),
                    sequence(
                            phrase("to").then(References.RECIPIENT),
                            Amounts.EQUAL_TO,
                            (recipient, amount) -> source -> scope -> {
                                var dealer = source.in(scope);
                                var dealtTo = recipient.in(scope);
                                return new Effect.DealDamage(dealer, amount.in(scope), dealtTo);
                            })));

    /** What follows the source of damage. */
    @Rule("120.1")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<Effect>>> DAMAGE = phrase("deals")
            .then(Parser.anyOf(
                    sequence(Amounts.NUMBER, DEALT, (amount, dealt) -> dealt.apply(amount)), COMPUTED_DAMAGE));

    /** What follows damage of which twice as much is dealt if the card that ended a revealing is of a kind. */
    @Rule({"120.1", "608.2c"})
    static final Parser<Phrase<UnaryOperator<List<Effect>>>> DOUBLED = sequence(
            phrase("If the revealed").then(Nouns.CARD),
            phrase("was").then(Words.ARTICLE).then(Types.SUBTYPE_NOUN).followedBy(","),
            References.THIS
                    .followedBy(phrase("deals double that damage instead"))
                    .followedBy("."),
            (cards, subtype, _) -> scope -> {
                var condition = new Condition.Matches(scope.lastRevealed(cards), new ObjectFilter.OfSubtype(subtype));
                return usual -> doubled(usual, condition);
            });

    /** A player other than the controller chooses a target for the ability, among what another player controls. */
    @Rule({"101.1", "115.1d", "603.3d"})
    static final Parser<Phrase<List<Effect>>> CHOOSES_TARGET = sequence(
            References.CONTROLLER.followedBy(phrase("chooses target")),
            Nouns.PERMANENT
                    .followedBy(phrase("another player controls"))
                    .followedBy(phrase("that shares a card type with it")),
            (controller, permanents) -> scope -> {
                var chooser = controller.in(scope);
                var it = scope.it();
                var kind = new Objects(
                        Zone.BATTLEFIELD,
                        Nouns.allOf(List.of(
                                permanents,
                                new ObjectFilter.ControlledBy(new Selection.Except(chooser)),
                                new ObjectFilter.SharesWith(Characteristic.CARD_TYPE, it))));
                var target = scope.target(new Target(Amount.of(1), new TargetKind.ChosenBy(chooser, kind)));
                scope.mention((Selection.OfObjects) target);
                return List.of();
            });

    @Rule({"701.12a", "701.12b"})
    static final Parser<Phrase<Effect>> EXCHANGE = opening("exchange control of those permanents")
            .thenReturn(scope -> new Effect.ExchangeControl(scope.both()));

    @Rule("608.2d")
    static final Parser<Phrase<Effect>> CHOOSE_COLOR =
            opening("choose a color").thenReturn(Phrase.of(new Effect.ChooseColor(new Selection.You())));

    @Rule({"201.4", "608.2d"})
    static final Parser<Phrase<Effect>> CHOOSE_CARD_NAME =
            opening("choose a card name").thenReturn(Phrase.of(new Effect.ChooseCardName(new Selection.You())));

    @Rule({"105.3", "608.2d"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> CHOSEN_COLOR = phrase(
                    "the color of your choice until end of turn")
            .thenReturn(changed -> List.of(
                    new Effect.ChooseColor(new Selection.You()),
                    new Effect.Apply(
                            new Continuous.Modify(
                                    changed,
                                    List.of(new Modification.SetColors(Set.of(new ColorChoice.ChosenColor())))),
                            Duration.Fixed.UNTIL_END_OF_TURN)));

    /** Protection from a quality that the card names, or from a color that the controller chooses then. */
    @Rule({"608.2d", "702.16a"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> PROTECTION_OF_CHOICE = phrase("protection from")
            .then(Parser.<ObjectFilter>anyOf(
                    Nouns.COLOR.map(ObjectFilter.OfColor::new), Nouns.TYPE.map(ObjectFilter.OfType::new)))
            .followedBy(phrase("or from the color of your choice until end of turn"))
            .map(quality -> changed -> List.of(new Effect.ChooseOne(
                    new Selection.You(),
                    List.of(
                            List.of(protection(changed, quality)),
                            List.of(
                                    new Effect.ChooseColor(new Selection.You()),
                                    protection(changed, new ObjectFilter.OfColor(new ColorChoice.ChosenColor())))))));

    /** An object gains for this turn the activated abilities that other objects have as the effect begins. */
    @Rule({"113.3b", "611.2c", "613.1f"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> ABILITIES_OF = phrase(
                    "all activated abilities of")
            .then(References.OBJECTS)
            .followedBy(phrase("until end of turn"))
            .map(others -> objects -> scope -> {
                var gaining = objects.in(scope);
                var abilities = new Modification.GainActivatedAbilities(others.in(scope));
                return List.of(new Effect.Apply(
                        new Continuous.Modify(gaining, List.of(abilities)), Duration.Fixed.UNTIL_END_OF_TURN));
            });

    /**
     * Everything that objects do, or that happens to them, after their description. What a permanent becomes without a
     * duration, it is until the end of the game.
     */
    @Rule("611.2a")
    static final Parser<Phrase<List<Effect>>> OBJECT_CLAUSE = sequence(
            References.OBJECTS,
            Parser.<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>anyOf(
                    phrase("gains")
                            .then(Parser.<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>anyOf(
                                    ABILITIES_OF,
                                    PROTECTION_OF_CHOICE.map(effects -> objects -> objects.map(effects)),
                                    ABILITIES_THIS_TURN.map(changes -> objects ->
                                            objects.map(thisTurn(changes)).map(List::of)))),
                    DAMAGE.map(damage -> source -> damage.apply(source).map(List::of)),
                    Parser.anyOf(
                                    GETS_THIS_TURN.map(Clauses::thisTurn),
                                    phrase("gain", "has", "have")
                                            .then(ABILITIES_THIS_TURN)
                                            .map(Clauses::thisTurn),
                                    CANT_BLOCK,
                                    IS_LAND_TYPE)
                            .map(effect -> objects -> objects.map(effect).map(List::of)),
                    phrase("becomes")
                            .then(Parser.<Function<Selection.OfObjects, List<Effect>>>anyOf(
                                    CHOSEN_COLOR,
                                    STILL_CREATURE.map(changes -> changed -> List.of(new Effect.Apply(
                                            new Continuous.Modify(changed, changes), Duration.Fixed.INDEFINITE)))))
                            .map(effects -> objects -> objects.map(effects))),
            (objects, clause) -> clause.apply(objects));

    /** The text of an object that changes, after "change the". */
    @Rule({"611.2a", "612.2"})
    static final Parser<Phrase<List<Effect>>> TEXT_OF = phrase("text of")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("by replacing all instances of one color word with another"
                    + " or one basic land type with another"))
            .map(objects -> objects.map(changed -> List.of(new Effect.Apply(
                    new Continuous.Modify(
                            changed,
                            List.of(new Modification.ReplaceWord(Set.of(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)))),
                    Duration.Fixed.INDEFINITE))));

    /** Changing the target of a spell or ability, or the text of an object. */
    @Rule({"115.7", "612.2"})
    static final Parser<Phrase<List<Effect>>> CHANGE_TARGET_OR_TEXT = opening("change the")
            .then(anyOf(
                    phrase("target of")
                            .then(References.OBJECTS)
                            .map(objects -> objects.map(changed -> List.of(new Effect.ChangeTarget(changed)))),
                    TEXT_OF));

    static final Parser<Phrase<Effect>> SACRIFICE_ALL = opening("sacrifice all")
            .then(Nouns.PERMANENT)
            .map(filter -> Phrase.of(new Effect.Sacrifice(
                    new Selection.You(), new Selection.Every(new Objects(Zone.BATTLEFIELD, filter)))));

    @Rule("500.8")
    static final Parser<Phrase<List<Effect>>> PHASES = opening("after this main phase")
            .followedBy(",")
            .followedBy(phrase("there is an additional combat phase followed by an additional main phase"))
            .thenReturn(Phrase.of(List.of(new Effect.AddPhases(
                    PhaseReference.THIS_MAIN_PHASE, List.of(Phase.COMBAT, Phase.POSTCOMBAT_MAIN)))));

    static final Parser<Phrase<List<Effect>>> DRAW_DIFFERENCE = opening("if")
            .then(References.TARGET_PLAYERS)
            .followedBy(phrase("has more cards in hand than you, draw cards equal to the difference"))
            .map(player -> player.map(target -> {
                var theirs = cardsInHand(target);
                var yours = cardsInHand(new Selection.You());
                var difference = new Amount.Sum(List.of(theirs, new Amount.Times(-1, yours)));
                return List.of(new Effect.If(
                        new Condition.Compare(theirs, Comparison.GREATER, yours),
                        List.of(new Effect.Draw(new Selection.You(), difference)),
                        List.of()));
            }));

    /** Everything that other players do, may do, or get, after their description. */
    static final Parser<Phrase<List<Effect>>> PLAYER_CLAUSE = sequence(
            References.PLAYERS,
            Parser.<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>>anyOf(
                    phrase("may")
                            .then(anyOf(
                                    CardClauses.MAY_PUT_FROM_HAND.map(put -> players -> players.map(put)),
                                    YOUR_ACTION.map(action -> players -> may(players, action)))),
                    phrase("adds")
                            .then(Parser.<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>>anyOf(
                                    anyOf(ManaClauses.ADDITIONAL, ManaClauses.FOR_EACH_OF_THEIRS, ManaClauses.MANA)
                                            .map(add -> players -> players.map(add)),
                                    ManaClauses.OF_TYPE_PRODUCED.map(add -> players -> scope ->
                                            add.apply(players.in(scope)).in(scope)))),
                    CardClauses.REPLACE_HAND.map(replace -> players -> players.map(replace)),
                    actions(THEIR_ACTION).map(actions -> players -> sameSubject(players, actions))),
            (players, clause) -> clause.apply(players));

    static final Parser<Phrase<List<Effect>>> YOUR_ACTIONS = anyOf(
            sequence(References.YOU, actions(YOUR_ACTION), Clauses::sameSubject),
            YOUR_ACTION.map(action -> action.apply(new Selection.You()).map(List::of)));

    static final Parser<Phrase<Effect>> SACRIFICE_OBJECT = opening("sacrifice")
            .then(anyOf(References.THIS_OBJECT, phrase("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::it)))
            .map(object -> object.map(sacrificed -> new Effect.Sacrifice(new Selection.You(), sacrificed)));

    static final Parser<Phrase<List<Effect>>> SIMPLE = anyOf(
            Parser.anyOf(
                            DESTROY,
                            ATTACHMENT,
                            TAP,
                            opening("untap")
                                    .then(anyOf(
                                            phrase("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::permanent),
                                            References.OBJECTS,
                                            References.CHOSEN))
                                    .map(objects -> objects.<Effect>map(Effect.Untap::new)),
                            COUNTER_SPELL,
                            REGENERATE,
                            MOVES,
                            PUT,
                            COUNTERS,
                            DISTRIBUTE,
                            REMOVE_COUNTERS,
                            SACRIFICE_OBJECT,
                            CardClauses.SEARCH,
                            CardClauses.FOUND_CARDS,
                            CardClauses.SHOW,
                            CardClauses.REVEAL_UNTIL,
                            CardClauses.REVEALED_CARDS,
                            CardClauses.CHOOSE_NAME,
                            EXCHANGE,
                            CardClauses.CHOOSE_CARD,
                            DamageClauses.PREVENTION,
                            CHOOSE_COLOR,
                            CHOOSE_CARD_NAME,
                            SACRIFICE_ALL,
                            X_IS,
                            CAST_COPY,
                            LAND_PLAYS,
                            GROUP_CHANGE,
                            MUST_BLOCK,
                            CONTROL_PLAYER)
                    .map(effect -> effect.map(List::of)),
            CREATE,
            ManaClauses.ADD.map(Phrase::of),
            THIS_TURN,
            PHASES,
            CardClauses.SORT_CARDS,
            CardClauses.PLAYER_SORTS,
            CHOOSES_TARGET,
            DamageClauses.PREVENT_FROM_SOURCE,
            DamageClauses.PREVENT_FROM_TARGET,
            DamageClauses.PREVENT_ALL_FROM_SOURCE,
            DamageClauses.REDIRECT,
            OBJECT_CLAUSE,
            CHANGE_TARGET_OR_TEXT,
            DRAW_DIFFERENCE,
            PLAYER_CLAUSE,
            YOUR_ACTIONS);

    /** What joins the instructions of one sentence. */
    static final Parser<?> JOINT = anyOf(
            string(",").optionallyFollowedBy(anyOf(phrase("then"), phrase("and")), (comma, _) -> comma), phrase("and"));

    /** What "you" may have another player do, as in "you may have target opponent lose 1 life". */
    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> HAVE = sequence(
            phrase("have").then(References.PLAYERS),
            playerAction(
                    Words::phrase,
                    Map.of("reveal", phrase("their hand").thenReturn(players -> scope -> revealHand(players, scope)))),
            (players, action) -> sameSubject(players, List.of(action)));

    /**
     * What a player may do. "May" governs every action that follows it without a subject of its own: "you may search
     * your library for a card, put that card onto the battlefield, then shuffle" is one choice.
     */
    @Rule({"608.2d", "603.5"})
    static final Parser<Phrase<List<Effect>>> MAY = sequence(
            opening("you may").then(anyOf(HAVE, SIMPLE)),
            JOINT.then(SIMPLE).zeroOrMore(),
            (first, others) ->
                    concat(prepend(first, others)).map(all -> List.of(new Effect.May(new Selection.You(), all))));

    /** A cost, with the verb that an effect uses for it. */
    static final Parser<Phrase<Cost>> PAYMENT = anyOf(
            phrase("pay")
                    .then(anyOf(Costs.MANA, Costs.LIFE.map(life -> new Cost(List.of(life)))))
                    .map(Phrase::of),
            Costs.NOT_PAYING.map(component -> component.map(part -> new Cost(List.of(part)))));

    /** What follows effects that happen only if "you" don't pay. */
    @Rule("118.12a")
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_YOU_PAY = PAYMENT.map(cost -> effects -> scope -> {
        var otherwise = effects.in(scope);
        return List.of(unless(new Selection.You(), cost.in(scope), otherwise));
    });

    /** What follows effects on an object that happen only if its controller does not pay. */
    @Rule("118.12a")
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_ITS_CONTROLLER_PAYS = phrase("its controller pays")
            .then(Costs.MANA)
            .map(cost -> effects -> scope -> {
                var otherwise = effects.in(scope);
                return List.of(unless(new Selection.ControllerOf(scope.it()), cost, otherwise));
            });

    /** What follows effects on a player that happen only if that player does not discard a card of a kind. */
    @Rule("118.12a")
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_THEY_DISCARD = sequence(
            phrase("they discard").then(Costs.QUANTITY),
            Nouns.CARD,
            (quantity, cards) -> effects -> scope -> {
                var otherwise = effects.in(scope);
                var player = scope.thatPlayer();
                var discarded = new Selection.Chosen(player, quantity, new Objects(new PlayerZone.Hand(player), cards));
                return List.of(unless(player, new Cost(List.of(new CostComponent.Discard(discarded))), otherwise));
            });

    /**
     * What follows effects that happen unless a player pays, or unless something is true, as in "unless an opponent was
     * dealt damage". What "you" pay and what is true of "you" both follow that word, which is read once.
     */
    @Rule({"118.12a", "608.2c"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS = phrase("unless")
            .then(Parser.anyOf(
                    phrase("you").then(anyOf(UNLESS_YOU_PAY, Conditions.OF_YOU.map(Clauses::unlessTrue))),
                    UNLESS_ITS_CONTROLLER_PAYS,
                    UNLESS_THEY_DISCARD,
                    Conditions.OF_OTHERS.map(Clauses::unlessTrue)));

    /**
     * What follows effects that happen only if something is true, as in "destroy target artifact if its mana value".
     */
    @Rule("608.2c")
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> ONLY_IF = phrase("if")
            .then(Conditions.AFTER)
            .map(condition -> effects -> scope -> {
                var then = effects.in(scope);
                return List.of(new Effect.If(condition.in(scope), then, List.of()));
            });

    /** The moment at which a delayed triggered ability does something. */
    @Rule({"511.2", "513.1", "603.7a"})
    static final Parser<TurnPart> LATER = phrase("at")
            .then(anyOf(
                    phrase("end of combat").thenReturn(TurnPart.END_OF_COMBAT),
                    phrase("the beginning of the next end step").thenReturn(TurnPart.END)));

    static final Parser<UnaryOperator<Phrase<List<Effect>>>> DELAYED = LATER.map(part -> effects -> scope -> {
        var delayed = effects.in(scope.later());
        return List.of(new Effect.Delay(
                new Ability.Triggered(
                        new EventPattern.StepBegins(part, new Selection.ActivePlayer()),
                        new Condition.Always(),
                        new Instructions.Plain(List.of(), delayed)),
                new Duration.None()));
    });

    static final Parser<Phrase<List<Effect>>> CLAUSE = anyOf(
            MAY,
            SIMPLE.optionallyFollowedBy(anyOf(UNLESS, ONLY_IF, DELAYED), (effects, change) -> change.apply(effects)));

    /** One or more instructions. "Then" says only that they are followed in order, which they always are. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> SENTENCE = sequence(
                    anyOf(phrase("Then").then(CLAUSE), CLAUSE),
                    JOINT.then(CLAUSE).zeroOrMore(),
                    Clauses::inOrder)
            .followedBy(".");

    @Rule("118.12")
    static final Parser<Phrase<List<Effect>>> IF_PAID = sequence(
            opening("you may")
                    .then(PAYMENT)
                    .followedBy(".")
                    .followedBy(phrase("If you do"))
                    .followedBy(","),
            SENTENCE,
            (cost, effects) -> scope -> {
                var price = cost.in(scope);
                return List.of(
                        new Effect.If(new Condition.Pays(new Selection.You(), price), effects.in(scope), List.of()));
            });

    /**
     * What a player may do, and what the player then also does. It is one choice: the second part happens only with the
     * first, and only if a condition that "and" adds is true as well.
     */
    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> IF_DONE = sequence(
            opening("you may")
                    .then(anyOf(HAVE, COPY_CARD, YOUR_ACTIONS))
                    .followedBy(".")
                    .followedBy(phrase("If you do")),
            phrase("and").then(CardClauses.GUESSED).optional().followedBy(","),
            SENTENCE,
            (first, condition, then) -> scope -> {
                var all = new ArrayList<>(first.in(scope));
                var also = condition.map(guessed -> guessed.in(scope));
                var rest = then.in(scope);
                all.addAll(also.map(guessed -> List.<Effect>of(new Effect.If(guessed, rest, List.of())))
                        .orElse(rest));
                return List.of(new Effect.May(new Selection.You(), all));
            });

    /**
     * What a player is told to do, and what happens if the player can't: the action is a cost, which the player pays if
     * able.
     */
    @Rule({"118.3", "118.12"})
    static final Parser<Phrase<List<Effect>>> IF_YOU_CANT = sequence(
            Costs.ACTION.followedBy(".").followedBy(phrase("If you can't")).followedBy(","),
            SENTENCE,
            (cost, effects) -> scope -> {
                var paid = new Condition.MustPay(new Selection.You(), new Cost(List.of(cost.in(scope))));
                return List.of(new Effect.If(new Condition.Unless(paid), effects.in(scope), List.of()));
            });

    /**
     * What can be true when a sentence is followed: what an object was like, as in "that land was nonbasic", or what
     * these instructions made happen, as in "that player discards an artifact card this way".
     */
    @Rule({"608.2c", "608.2h", "608.2i"})
    static final Parser<Phrase<Condition>> OUTCOME = anyOf(
            sequence(
                    References.THAT_OBJECT.followedBy(phrase("was")),
                    Nouns.ADJECTIVE,
                    (object, quality) -> object.map(that -> new Condition.Matches(that, quality))),
            sequence(
                    References.PLAYERS.followedBy(phrase("discards")).followedBy(Words.ARTICLE),
                    Nouns.CARD.followedBy(phrase("this way")),
                    (players, cards) -> players.map(player ->
                            new Condition.Happened(new EventPattern.Discard(player, cards), Period.THIS_WAY))));

    /** A sentence that is followed only if something is true by then. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> IF_TRUE =
            sequence(phrase("If").then(OUTCOME).followedBy(","), SENTENCE, (condition, effects) -> scope -> {
                var outcome = condition.in(scope);
                return List.of(new Effect.If(outcome, effects.in(scope), List.of()));
            });

    /**
     * What follows damage to an object, and deals other damage to it if it is of a kind: "If it's an artifact creature,
     * this spell deals 4 damage to it instead". "It" is what the sentence before deals damage to.
     */
    @Rule({"120.1", "608.2c"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> DAMAGE_INSTEAD = sequence(
            phrase("If it's").then(Words.ARTICLE).then(Nouns.PERMANENT).followedBy(","),
            References.THIS_OBJECT.followedBy(phrase("deals")),
            Amounts.NUMBER.followedBy(phrase("damage to it instead")).followedBy("."),
            (kind, source, amount) -> usual -> scope -> {
                var first = usual.in(scope);
                return List.of(otherDamage(first, kind, source.in(scope), amount));
            });

    /** Permanents become creatures, and keep their other types. */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<Phrase<List<Effect>>> ANIMATION = sequence(
            References.EVERY.followedBy(phrase("become")),
            Changes.CREATURE.followedBy(phrase("until end of turn")).followedBy("."),
            phrase("They're still").then(Nouns.TYPE).followedBy("."),
            (objects, changes, _) -> objects.map(changed -> List.of(
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN))));

    /** A sentence about the destruction before it. */
    @Rule({"608.2c", "701.19c"})
    static final Parser<String> NO_REGENERATION = phrase(
                    "It", "They", "That creature", "The creature", "A creature destroyed this way")
            .followedBy(phrase("can't be regenerated"))
            .followedBy(".");

    /**
     * A sentence of its own after one that ends with "if you had no cards in hand at the beginning of this turn": "had"
     * is about the same moment, the only one that the sentence before named.
     */
    @Rule({"500.1", "608.2c", "608.2i"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> IF_HAD_A_CARD = phrase("If you had a card in hand")
            .followedBy(",")
            .then(SENTENCE)
            .map(then -> effects -> scope -> {
                var first = effects.in(scope);
                if (first.size() != 1
                        || !(first.getFirst() instanceof Effect.If(var condition, var _, var other))
                        || !condition.equals(Conditions.HAD_NO_CARDS)
                        || !other.isEmpty()) {
                    throw new UnclearTextException("It is not clear when the player had a card in hand");
                }
                return List.of(first.getFirst(), new Effect.If(Conditions.HAD_A_CARD, then.in(scope), List.of()));
            });

    /**
     * The player with the lowest life total gains control of an object. The sentence after it says who chooses among
     * players that are tied, and it repeats what that player gains control of.
     */
    @Rule({"119.1", "608.2d", "611.2a"})
    static final Parser<Phrase<List<Effect>>> LOWEST_LIFE = sequence(
            opening("the player with the lowest life total gains control of")
                    .then(References.THIS_OBJECT)
                    .followedBy("."),
            phrase("If two or more players are tied for lowest life total, you choose one of them,"
                            + " and that player gains control of")
                    .then(References.THIS_OBJECT)
                    .followedBy("."),
            (gained, again) -> scope -> {
                var objects = gained.in(scope);
                if (!objects.equals(again.in(scope))) {
                    throw new UnclearTextException("The player that is chosen gains control of something else");
                }
                var player = new Selection.WithLifeTotal(Extreme.LOWEST, new Selection.You());
                return List.of(new Effect.Apply(
                        new Continuous.Modify(objects, List.of(new Modification.ChangeController(player))),
                        Duration.Fixed.INDEFINITE));
            });

    /** Everything that a spell or ability does. */
    static final Parser<Phrase<List<Effect>>> EFFECTS = sequence(
                    anyOf(
                            IF_PAID,
                            IF_DONE,
                            IF_YOU_CANT,
                            IF_TRUE,
                            ANIMATION,
                            CardClauses.DEPENDING_ON_TYPE,
                            CardClauses.NAME_AND_REVEAL,
                            Processes.COIN_FLIPS,
                            Processes.CONTEST,
                            Processes.FLIPS_UNTIL,
                            Processes.IF_FLIPPED,
                            Processes.AUCTION,
                            LOWEST_LIFE,
                            SENTENCE.optionallyFollowedBy(ManaClauses.INSTEAD, (usual, instead) -> usual.map(instead))
                                    .optionallyFollowedBy(DOUBLED, Clauses::instead)
                                    .optionallyFollowedBy(DAMAGE_INSTEAD, (usual, instead) -> instead.apply(usual))),
                    anyOf(
                                    NO_REGENERATION.thenReturn(Following.NO_REGENERATION),
                                    EXILE_INSTEAD.thenReturn(Following.EXILE))
                            .optional(),
                    (effects, following) -> following
                            .map(sentence -> switch (sentence) {
                                case NO_REGENERATION -> withoutRegeneration(effects);
                                case EXILE -> exiledInstead(effects);
                            })
                            .orElse(effects))
            .optionallyFollowedBy(IF_HAD_A_CARD, (effects, otherwise) -> otherwise.apply(effects))
            .atLeastOnce()
            .map(Clauses::concat);

    private Clauses() {}

    /** Each of the players shuffles their own hand and graveyard into their own library. */
    @Rule({"701.24c", "701.24d"})
    private static Effect handAndGraveyardIntoLibrary(Selection.OfPlayers players) {
        return new Effect.ShuffleInto(
                players,
                new Selection.Together(List.of(
                        new Selection.Every(new Objects(new PlayerZone.Hand(players), new ObjectFilter.Any())),
                        new Selection.Every(new Objects(new PlayerZone.Graveyard(players), new ObjectFilter.Any())))),
                new PlayerZone.Library(players));
    }

    /** Applies a sentence that changes the instructions before it, which are read first. */
    @Rule("608.2c")
    private static Phrase<List<Effect>> instead(
            Phrase<List<Effect>> usual, Phrase<UnaryOperator<List<Effect>>> instead) {
        return scope -> {
            var effects = usual.in(scope);
            return instead.in(scope).apply(effects);
        };
    }

    /** Returns instructions that deal twice the damage of their last sentence if a condition is true. */
    @Rule({"120.1", "608.2c"})
    private static List<Effect> doubled(List<Effect> usual, Condition condition) {
        if (usual.isEmpty()
                || !(usual.getLast() instanceof Effect.DealDamage(var source, Damage.To(var amount, var recipients)))) {
            throw new UnclearTextException("It is not clear which damage \"that damage\" is");
        }
        var twice = new Effect.DealDamage(source, new Damage.To(new Amount.Times(2, amount), recipients));
        var all = new ArrayList<>(usual.subList(0, usual.size() - 1));
        all.add(new Effect.If(condition, List.of(twice), List.of(usual.getLast())));
        return all;
    }

    /**
     * Returns the creation of tokens, followed by what the text says that X is: the tokens must then have X in their
     * size.
     */
    @Rule({"107.3", "107.3c"})
    private static List<Effect> whereX(Effect.CreateTokens create, Optional<Amount> x) {
        if (x.isEmpty()) {
            return List.of(create);
        }
        var variable = new PrintedNumber.X();
        if (!(create.token() instanceof TokenDefinition token
                        && token.stats() instanceof Stats.Creature(var power, var toughness))
                || !(power.equals(variable) || toughness.equals(variable))) {
            throw new UnclearTextException("X is defined but not used");
        }
        return List.of(create, new Effect.XIs(x.get()));
    }

    @Rule({"611.2a", "702.16a"})
    private static Effect protection(Selection.OfObjects changed, ObjectFilter quality) {
        return new Effect.Apply(
                new Continuous.Modify(
                        changed, List.of(new Modification.GainAbility(new KeywordAbility.Protection(quality)))),
                Duration.Fixed.UNTIL_END_OF_TURN);
    }

    /**
     * Returns damage that is other damage if what it is dealt to is of a kind. The sentence before must deal damage
     * from the same source to one object, which is "it".
     */
    @Rule({"120.1", "608.2c"})
    private static Effect otherDamage(
            List<Effect> usual, ObjectFilter kind, Selection.OfObjects source, Amount amount) {
        if (usual.size() != 1
                || !(usual.getFirst() instanceof Effect.DealDamage(var dealer, Damage.To(var _, var recipients)))
                || !(recipients instanceof Selection.OfObjects it)
                || !dealer.equals(source)) {
            throw new UnclearTextException("It is not clear what the other damage is dealt to instead");
        }
        return new Effect.If(
                new Condition.Matches(it, kind), List.of(new Effect.DealDamage(source, amount, it)), usual);
    }

    /** Returns instructions that counter a spell, which is exiled if it is countered that way. */
    @Rule({"608.2c", "614.1a", "701.6a"})
    private static Phrase<List<Effect>> exiledInstead(Phrase<List<Effect>> effects) {
        return effects.map(all -> {
            if (all.size() != 1 || !(all.getFirst() instanceof Effect.Counter(var spell))) {
                throw new UnclearTextException("No spell is countered before \"if that spell is countered this way\"");
            }
            return List.of(
                    all.getFirst(),
                    new Effect.Apply(
                            new Continuous.Replace(
                                    new EventPattern.Countered(ObjectFilter.among(spell)),
                                    new Replacement.DoInstead(List.of(new Effect.Exile(spell))),
                                    Uses.ONCE),
                            new Duration.None()));
        });
    }

    /** Returns every permanent of a kind that is attached to an object. */
    @Rule("301.5a")
    private static Selection.OfObjects attachedTo(Selection.OfObjects object, ObjectFilter filter) {
        return new Selection.Every(
                new Objects(Zone.BATTLEFIELD, Nouns.allOf(List.of(filter, new ObjectFilter.AttachedTo(object)))));
    }

    private static Selection.OfObjects withAttached(Selection.OfObjects object, ObjectFilter filter) {
        return new Selection.Together(List.of(object, attachedTo(object, filter)));
    }

    /** Returns what makes effects happen only if a condition is not true. */
    @Rule("608.2c")
    private static UnaryOperator<Phrase<List<Effect>>> unlessTrue(Condition condition) {
        return effects -> effects.map(all -> List.of(new Effect.If(new Condition.Unless(condition), all, List.of())));
    }

    private static List<Modification> with(Modification size, List<Modification> abilities) {
        return Stream.concat(Stream.of(size), abilities.stream()).toList();
    }

    /** Returns the effect that changes objects until the end of the turn. */
    @Rule("611.2a")
    private static Function<Selection.OfObjects, Effect> thisTurn(List<Modification> changes) {
        return changed -> new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN);
    }

    /** Returns the amount that a sentence gives to X, which the words before it must then use. */
    @Rule("107.3")
    private static Amount defined(Amount amount, Optional<Amount> x) {
        if (x.isPresent() && !(amount instanceof Amount.X)) {
            throw new UnclearTextException("X is defined but not used");
        }
        return x.orElse(amount);
    }

    /** Returns changes in which X is the amount that the sentence gives it. */
    @Rule("107.3")
    private static List<Modification> defined(List<Modification> changes, Optional<Amount> x) {
        if (x.isEmpty()) {
            return changes;
        }
        var size = new Modification.AddPowerAndToughness(new Size.Each(new Amount.X()));
        if (!changes.contains(size)) {
            throw new UnclearTextException("X is defined but not used");
        }
        return changes.stream()
                .map(change ->
                        change.equals(size) ? new Modification.AddPowerAndToughness(new Size.Each(x.get())) : change)
                .toList();
    }

    @Rule("108.3")
    private static Selection.OfPlayers ownerOf(Selection.OfObjects moved) {
        return new Selection.OwnerOf(moved);
    }

    /**
     * Moves objects. When the destination depends on each object of a group, as in "to their owners' hands", the group
     * is taken one object at a time, and the destination is about that one.
     */
    @Rule({"108.3", "608.2f"})
    private static Effect move(Selection.OfObjects moved, Function<Selection.OfObjects, Destination> to) {
        var isGroup =
                moved instanceof Selection.Every || moved instanceof Selection.Chosen || moved instanceof Selection.Top;
        var forOne = to.apply(new Selection.Each.It());
        if (!isGroup || forOne.equals(to.apply(moved))) {
            return new Effect.Move(moved, to.apply(moved));
        }
        return new Effect.Move(
                new Selection.Each(moved instanceof Selection.Every(var objects) ? objects : moved), forOne);
    }

    private static Phrase<List<Effect>> may(
            Phrase<Selection.OfPlayers> subject, Function<Selection.OfPlayers, Phrase<Effect>> action) {
        return scope -> {
            var players = subject.in(scope);
            return List.of(new Effect.May(players, List.of(action.apply(players).in(scope))));
        };
    }

    /** Actions with the same subject. "Then" says only that they are followed in order, which they always are. */
    @Rule("608.2c")
    private static <T> Parser<List<T>> actions(Parser<T> action) {
        return Lists.joinedList(action, phrase("and", "then"));
    }

    /**
     * What players do, with the form of the verb that their person takes. Each verb is read once: what only some
     * players can be told follows the same verb, after what every player can be told.
     */
    private static Parser<Function<Selection.OfPlayers, Phrase<Effect>>> playerAction(
            Function<String, Parser<String>> verb,
            Map<String, Parser<Function<Selection.OfPlayers, Phrase<Effect>>>> more) {
        var usual = new LinkedHashMap<String, Parser<Function<Selection.OfPlayers, Phrase<Effect>>>>();
        usual.put("draw", Amounts.CARDS.map(amount -> players -> Phrase.of(new Effect.Draw(players, amount))));
        usual.put(
                "discard",
                Amounts.CARDS.map(amount ->
                        players -> Phrase.of(new Effect.Discard(players, new Discarded.CardsOfChoice(amount)))));
        usual.put("mill", Amounts.CARDS.map(amount -> players -> Phrase.of(new Effect.Mill(players, amount))));
        usual.put("reveal", phrase("your hand").thenReturn(players -> scope -> {
            scope.mention(new Selection.Revealed());
            return new Effect.Reveal(players, inHand(players, new ObjectFilter.Any()));
        }));
        usual.put(
                "gain", Amounts.LIFE.map(amount -> players -> amount.map(life -> new Effect.GainLife(players, life))));
        usual.put(
                "lose", Amounts.LIFE.map(amount -> players -> amount.map(life -> new Effect.LoseLife(players, life))));
        usual.put(
                "sacrifice",
                sequence(
                                Parser.anyOf(Words.ARTICLE.thenReturn(Amount.of(1)), Amounts.NUMBER),
                                Nouns.PERMANENT,
                                Clauses::sacrifice)
                        .optionallyFollowedBy(phrase("of their choice")));
        var actions = usual.entrySet().stream()
                .map(action -> verb.apply(action.getKey())
                        .then(
                                more.containsKey(action.getKey())
                                        ? Parser.anyOf(action.getValue(), more.get(action.getKey()))
                                        : action.getValue()));
        return Stream.concat(actions, Stream.of(verb.apply("shuffle").then(SHUFFLED)))
                .collect(Parser.or());
    }

    private static Parser<Phrase<Effect>> onObjects(String verb, Function<Selection.OfObjects, Effect> effect) {
        return opening(verb).then(References.OBJECTS).map(objects -> objects.map(effect));
    }

    @Rule("701.20a")
    private static Effect revealHand(Selection.OfPlayers players, Scope scope) {
        scope.mention(new Selection.Revealed());
        return new Effect.Reveal(players, inHand(players, new ObjectFilter.Any()));
    }

    private static Amount cardsInHand(Selection.OfPlayers player) {
        return new Amount.Count(new Objects(new PlayerZone.Hand(player), new ObjectFilter.Any()));
    }

    private static Selection.OfObjects inHand(Selection.OfPlayers players, ObjectFilter cards) {
        return new Selection.Every(new Objects(new PlayerZone.Hand(players), cards));
    }

    /** The instructions of a sentence. What follows a choice must be part of it: anything else is unclear. */
    private static Phrase<List<Effect>> inOrder(Phrase<List<Effect>> first, List<Phrase<List<Effect>>> others) {
        return concat(prepend(first, others)).map(all -> {
            if (all.size() > 1 && all.getFirst() instanceof Effect.May && !others.isEmpty()) {
                throw new UnclearTextException("What follows \"you may\" in the same sentence is not a plain action");
            }
            return all;
        });
    }

    private static <T> List<T> prepend(T first, List<T> others) {
        return Stream.concat(Stream.of(first), others.stream()).toList();
    }

    /** Several actions of the same players, whose description is read only once, because it can add a target. */
    private static Phrase<List<Effect>> sameSubject(
            Phrase<Selection.OfPlayers> subject, List<Function<Selection.OfPlayers, Phrase<Effect>>> actions) {
        return scope -> {
            var players = subject.in(scope);
            return Phrase.<Effect>all(actions.stream()
                            .map(action -> action.apply(players))
                            .toList())
                    .in(scope);
        };
    }

    private static Effect orRemoveOne(Effect effect) {
        if (!(effect instanceof Effect.PutCounters put) || !put.amount().equals(Amount.of(1))) {
            throw new UnclearTextException("It is not clear which counter \"one\" is");
        }
        return new Effect.ChooseOne(
                new Selection.You(),
                List.of(List.of(put), List.of(new Effect.RemoveCounters(put.objects(), Amount.of(1), put.kind()))));
    }

    private static Function<Selection.OfPlayers, Phrase<Effect>> sacrifice(Quantity quantity, ObjectFilter permanents) {
        return players -> scope -> {
            scope.mentionSacrificed();
            return new Effect.Sacrifice(players, new Sacrificable.PermanentsOfChoice(quantity, permanents));
        };
    }

    /** Adds that what the sentence before destroys can't be regenerated. */
    @Rule({"608.2c", "701.19c"})
    private static Phrase<List<Effect>> withoutRegeneration(Phrase<List<Effect>> effects) {
        return scope -> withoutRegeneration(effects.in(scope), scope);
    }

    private static List<Effect> withoutRegeneration(List<Effect> effects, Scope scope) {
        if (effects.size() != 1) {
            throw new UnclearTextException("It is not clear what can't be regenerated");
        }
        var destroyed = destroyed(effects.getFirst());
        if (destroyed instanceof Selection.Subject || destroyed instanceof Selection.This) {
            return List.of(effects.getFirst(), new Effect.CantBeRegenerated(destroyed));
        }
        var they = scope.subject(destroyed);
        return List.of(destroying(effects.getFirst(), they), new Effect.CantBeRegenerated(they));
    }

    /** Returns the effect with what it destroys as a subject, which "they" then refers to. */
    @Rule("608.2c")
    private static Effect destroying(Effect effect, Selection.Subject subject) {
        return switch (effect) {
            case Effect.Destroy _ -> new Effect.Destroy(subject);
            case Effect.May may ->
                new Effect.May(may.player(), List.of(destroying(may.effects().getFirst(), subject)));
            default -> throw new UnclearTextException("Nothing is destroyed that could be regenerated");
        };
    }

    private static Selection.OfObjects destroyed(Effect effect) {
        return switch (effect) {
            case Effect.Destroy destroy -> destroy.objects();
            case Effect.May may
            when may.effects().size() == 1 -> destroyed(may.effects().getFirst());
            default -> throw new UnclearTextException("Nothing is destroyed that could be regenerated");
        };
    }

    /** One amount is the damage itself; several are dealt together. */
    private static Damage damage(List<Damage.To> portions) {
        return portions.size() == 1 ? portions.getFirst() : new Damage.AllOf(portions);
    }

    private static Phrase<List<Damage.To>> alsoTo(Phrase<List<Damage.To>> first, Phrase<Selection> recipient) {
        return scope -> {
            var portions = first.in(scope);
            if (portions.size() != 1) {
                throw new UnclearTextException("It is not clear how much damage the last group is dealt");
            }
            var both = new Selection.Together(List.of(portions.getFirst().recipients(), recipient.in(scope)));
            return List.of(new Damage.To(portions.getFirst().amount(), both));
        };
    }

    private static <T> Phrase<List<T>> concat(List<Phrase<List<T>>> parts) {
        return Phrase.all(parts).map(all -> all.stream().flatMap(List::stream).toList());
    }

    @Rule("118.12a")
    private static Effect unless(Selection.OfPlayers player, Cost cost, List<Effect> effects) {
        return new Effect.If(new Condition.Unless(new Condition.Pays(player, cost)), effects, List.of());
    }

    /** A sentence about the sentence before it. */
    enum Following {
        NO_REGENERATION,
        EXILE
    }
}
