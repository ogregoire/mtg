package be.imgn.mtg.parser;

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
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.ability.TargetKind;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.CounterKind;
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
import be.imgn.mtg.oracle.type.CardType;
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
    /** The hand of "you". */
    static final PlayerZone YOUR_HAND = new PlayerZone.Hand(new Selection.You());

    /** All creatures on the battlefield. */
    static final Selection.OfObjects ALL_CREATURES =
            new Selection.Every(new Objects(Zone.BATTLEFIELD, new ObjectFilter.OfType(CardType.CREATURE)));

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
            opening("this")
                    .then(Parser.anyOf(
                            phrase("card from your graveyard").then(TO).map(destination -> {
                                var card = new Selection.In(
                                        new PlayerZone.Graveyard(new Selection.You()), new Selection.This());
                                return Phrase.of(new Effect.Move(card, destination.apply(card)));
                            }),
                            sequence(References.THIS_ONE, TO, Clauses::moved))),
            sequence(
                    anyOf(
                            References.OTHER_TARGET,
                            References.SEVERAL_TARGET_OBJECTS,
                            References.REFERRED,
                            References.IT),
                    TO,
                    Clauses::moved));

    /** The permanents that are exiled with the object that they are attached to: "and all Auras attached to it". */
    @Rule("301.5a")
    static final Parser<ObjectFilter> AND_ATTACHED =
            phrase("and").then(Words.ALL_WITHIN).then(Nouns.PERMANENT).followedBy(phrase("attached to it"));

    /** What happens to everything of a kind that is exiled: only that, with what is attached, or an auction. */
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>.OrEmpty ALL_EXILED =
            Processes.AUCTION.or(AND_ATTACHED
                    .optional()
                    .map(attached -> objects -> exiled(objects, attached).map(List::of)));

    /**
     * What is exiled after "exile all other cards": those that were revealed, or cards of a kind in a zone, which the
     * words after "cards" tell.
     */
    @Rule({"406.1", "701.20b"})
    static final Parser<Phrase<List<Effect>>> OTHER_CARDS_TO_EXILE = Parser.anyOf(
            CardClauses.OTHER_REVEALED.map(Clauses::one),
            sequence(
                    Nouns.CARDS_IN_PLACE.map(noun -> Phrase.<Selection.OfObjects>of(
                            new Selection.Every(noun.apply(Nouns.Description.NONE.after(Nouns.OTHER))
                                    .objects()))),
                    ALL_EXILED,
                    (objects, rest) -> rest.apply(objects)));

    /** What is exiled after "exile all". "Other" can begin the cards that were revealed and a description. */
    @Rule("406.1")
    static final Parser<Phrase<List<Effect>>> ALL_TO_EXILE = Parser.anyOf(
            opening("other")
                    .then(Parser.anyOf(
                            Nouns.CARD_WORD.then(OTHER_CARDS_TO_EXILE),
                            sequence(
                                    References.EVERY_OTHER_BUT_CARDS,
                                    ALL_EXILED,
                                    (objects, rest) -> rest.apply(objects)))),
            sequence(
                    anyOf(References.EXILED_WITH_THIS.map(Phrase::of), References.EVERY_ONE_BUT_OTHER),
                    ALL_EXILED,
                    (objects, rest) -> rest.apply(objects)));

    @Rule("400.7")
    static final Parser<Phrase<Effect>> RETURN = opening("return").then(RETURNED);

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
                    opening("unattach")
                            .then(Words.ALL_WITHIN)
                            .then(Nouns.PERMANENT)
                            .followedBy(phrase("from")),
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

    /** The value that the text gives to the X of a cost, after "X". */
    @Rule("107.3c")
    static final Parser<Phrase<Effect>> X_IS = sequence(
            phrase("is the").then(Amounts.STAT).followedBy(phrase("of")),
            References.OBJECTS,
            (stat, objects) -> objects.map(measured -> new Effect.XIs(new Amount.StatOf(stat, measured))));

    /** A copy of a card, which later words call "the copy". */
    @Rule("707.12")
    static final Parser<Phrase<List<Effect>>> COPY_CARD = opening("copy")
            .then(anyOf(
                    Words.ALL.then(References.EXILED_WITH_THIS).map(Phrase::of),
                    opening("the")
                            .then(anyOf(
                                    References.THE_EXILED.map(Phrase::of),
                                    phrase("other").<Phrase<Selection.OfObjects>>thenReturn(Scope::theOther)))))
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

    /** The counters that are put on objects, after the words that say how many. */
    @Rule("122.6")
    static final Parser<Function<Amount, Phrase<Effect>>> COUNTERS_OF_KIND = sequence(
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on")),
            References.OBJECTS,
            WHERE_X.optional(),
            (kind, objects, x) -> amount -> objects.map(on -> new Effect.PutCounters(on, defined(amount, x), kind)));

    /** Counters that are put on an object, or one of that kind that is removed from it, as the controller chooses. */
    @Rule({"122.6", "608.2d"})
    static final Parser<Function<Amount, Phrase<Effect>>> COUNTERS_OR_REMOVAL = COUNTERS_OF_KIND.optionallyFollowedBy(
            phrase("or remove one from it"),
            (counters, _) -> amount -> counters.apply(amount).map(Clauses::orRemoveOne));

    /**
     * What "put" moves and where, or the counters that it puts on objects. What begins both is read once: "a", which a
     * card or a counter can follow, a number, which targets or counters can follow, and "that".
     */
    @Rule({"110.5b", "122.6", "401.4"})
    static final Parser<Phrase<List<Effect>>> PUT = opening("put")
            .then(Parser.<Phrase<List<Effect>>>anyOf(
                    phrase("a")
                            .then(Parser.<Phrase<Effect>>anyOf(
                                    sequence(
                                            References.CHOSEN_ONES,
                                            PUT_WHERE,
                                            (chosen, where) -> moved(chosen.apply(Amount.of(1)), where)),
                                    COUNTERS_OR_REMOVAL.map(counters -> counters.apply(Amount.of(1)))))
                            .map(Clauses::one),
                    phrase("an")
                            .then(sequence(
                                    References.CHOSEN_ONES,
                                    PUT_WHERE,
                                    (chosen, where) -> moved(chosen.apply(Amount.of(1)), where)))
                            .map(Clauses::one),
                    sequence(References.UP_TO_OBJECTS, PUT_WHERE, Clauses::moved)
                            .map(Clauses::one),
                    sequence(
                                    Amounts.NUMBER,
                                    Parser.<Function<Amount, Phrase<Effect>>>anyOf(
                                            sequence(
                                                    References.TARGETS_AFTER_NUMBER,
                                                    PUT_WHERE,
                                                    (targets, where) -> amount -> moved(targets.apply(amount), where)),
                                            COUNTERS_OR_REMOVAL),
                                    (amount, rest) -> rest.apply(amount))
                            .map(Clauses::one),
                    Words.TARGET
                            .then(sequence(References.ONE_TARGET_OBJECT, PUT_WHERE, Clauses::moved))
                            .map(Clauses::one),
                    phrase("that")
                            .then(anyOf(
                                    phrase("many")
                                            .then(COUNTERS_OR_REMOVAL)
                                            .map(counters -> counters.apply(new Amount.EventAmount())),
                                    CardClauses.PUT_THAT_FOUND))
                            .map(Clauses::one),
                    CardClauses.PUT_FOUND.map(Clauses::one),
                    CardClauses.REVEALED_ON_BOTTOM.map(Clauses::one),
                    Words.ALL_WITHIN.then(CardClauses.SORTED)));

    /** Counters that are distributed among targets, of which each gets at least one. */
    @Rule({"122.6", "601.2d"})
    static final Parser<Phrase<Effect>> DISTRIBUTE = sequence(
            opening("distribute").then(Amounts.NUMBER),
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("among")),
            References.TARGET_OBJECT,
            (total, kind, targets) ->
                    targets.map(among -> new Effect.DistributeCounters(total, kind, (Selection.Subject) among)));

    /** The counters that the condition of the ability is about, all removed: "remove all of them from it". */
    @Rule({"122.1", "608.2c"})
    static final Parser<Phrase<Effect>> THEM_FROM = phrase("of them from")
            .then(References.OBJECTS)
            .map(objects -> scope -> {
                var from = objects.in(scope);
                scope.count(new Amount.RemovedCounters());
                return new Effect.RemoveCounters(from, new Removed.All(), scope.counters());
            });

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
            .followedBy(phrase("controls attack").followedBy(Words.THIS_TURN).followedBy(phrase("if able")))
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
    static final Parser<List<Modification>> STILL_CREATURE =
            Words.ARTICLE.then(Changes.CREATURE).followedBy(Nouns.STILL_A);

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

    /** Control of a player during the next turn that the player takes, after "you". */
    @Rule({"724.1", "724.1b"})
    static final Parser<Phrase<Effect>> CONTROL_PLAYER = phrase("control")
            .then(References.TARGET_PLAYERS)
            .followedBy(phrase("during"))
            .followedBy(phrase("that player's next turn", "their next turn"))
            .map(players -> players.map(controlled -> new Effect.ControlPlayer(
                    new Selection.You(), controlled, new TurnReference.NextTurnOf(controlled))));

    /**
     * All creatures must block a creature this turn, whichever creatures these are by then, after "all creatures". Only
     * creatures can block, so the effect is about everything that is able to.
     */
    @Rule({"509.1a", "509.1c", "611.2c"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> MUST_BLOCK = phrase(
                    "able to block")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("this turn do so"))
            .map(objects -> blockers -> scope -> {
                if (!blockers.in(scope).equals(ALL_CREATURES)) {
                    throw new UnclearTextException("Only all creatures are told to block if able");
                }
                return List.of(new Effect.Apply(
                        new Continuous.MustBlock(new ObjectFilter.Any(), ObjectFilter.among(objects.in(scope))),
                        Duration.Fixed.UNTIL_END_OF_TURN));
            });

    /** What happens to a spell instead, when the sentence before counters it, after "If that spell". */
    @Rule({"608.2c", "614.1a", "701.6a"})
    static final Parser<String> EXILE_INSTEAD = phrase(
                    "is countered this way, exile it instead of putting it into its owner's graveyard")
            .followedBy(".");

    /** More lands that "you" may play this turn, after "you may". */
    @Rule("305.2")
    static final Parser<Phrase<Effect>> LAND_PLAYS = phrase("play")
            .then(Parser.anyOf(
                    phrase("an additional land").thenReturn(Amount.of(1)),
                    phrase("up to").then(Amounts.NUMBER).followedBy(phrase("additional lands"))))
            .followedBy(Words.THIS_TURN)
            .map(amount -> Phrase.of(new Effect.Apply(
                    new Continuous.AdditionalLandPlays(new Selection.You(), amount),
                    Duration.Fixed.UNTIL_END_OF_TURN)));

    /** What creatures can't do this turn, after "can't". */
    @Rule({"509.1a", "611.2a"})
    static final Parser<Function<Selection.OfObjects, Effect>> BLOCK = phrase("block")
            .followedBy(Words.THIS_TURN)
            .thenReturn(blockers -> new Effect.Apply(
                    new Continuous.CantBlock(ObjectFilter.among(blockers)), Duration.Fixed.UNTIL_END_OF_TURN));

    static final Parser<Function<Selection.OfObjects, Effect>> CANT_BLOCK =
            phrase("can't").then(BLOCK);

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

    /** What other players put somewhere after "puts a": a counter on objects, or a card on their library. */
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> PUTS_A = Parser.anyOf(
            COUNTERS_OF_KIND.map(counters -> _ -> one(counters.apply(Amount.of(1)))),
            Nouns.CARD
                    .followedBy(phrase("from their hand on top of their library"))
                    .map(cards -> players -> Phrase.of(List.of(new Effect.Move(
                            new Selection.Chosen(
                                    players, Amount.of(1), new Objects(new PlayerZone.Hand(players), cards)),
                            new Destination.OnTop(new PlayerZone.Library(players)))))));

    /** As many counters as the number of the event, which other players put on objects, after "puts that". */
    @Rule("608.2h")
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> PUTS_THAT_MANY =
            phrase("many").then(COUNTERS_OF_KIND).map(counters -> _ -> one(counters.apply(new Amount.EventAmount())));

    /** What other players gain besides life, after "gains". */
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> GAINS_CONTROL = phrase("control of")
            .then(References.OBJECTS)
            .map(objects -> players -> objects.map(gained -> new Effect.Apply(
                    new Continuous.Modify(gained, List.of(new Modification.ChangeController(players))),
                    Duration.Fixed.INDEFINITE)));

    /** A player other than the controller chooses a target for the ability, among what another player controls. */
    @Rule({"101.1", "115.1d", "603.3d"})
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> CHOOSES_TARGET = Words.TARGET_WITHIN
            .then(Nouns.PERMANENT)
            .followedBy(phrase("another player controls"))
            .followedBy(phrase("that shares a card type with it"))
            .map(permanents -> chooser -> scope -> {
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

    /** What another player does, as in "draws a card". It needs a subject, because it is never about the controller. */
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> THEIR_ACTION = theirAction(PUTS_THAT_MANY);

    /**
     * What "the player" does, who revealed cards from a library: that player alone also puts the card that ended the
     * revealing onto the battlefield.
     */
    static final Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> THE_PLAYERS_ACTION =
            theirAction(Parser.anyOf(PUTS_THAT_MANY, CardClauses.SORTS.map(ByRevealer::new)));

    /** What damage is dealt to. */
    @Rule("120.1")
    static final Parser<Phrase<Selection>> DAMAGE_TO = phrase("damage to").then(References.RECIPIENT);

    @Rule("120.1")
    static final Parser<Phrase<Damage.To>> PORTION = sequence(
            Amounts.NUMBER, DAMAGE_TO, (amount, recipient) -> recipient.map(dealtTo -> new Damage.To(amount, dealtTo)));

    /**
     * What a sentence says of players, after their description, with what changes it. These rules are defined after the
     * damage that they can follow: "deals 2 damage to target creature and each player discards a card".
     */
    @Rule("608.2c")
    static final Parser.Rule<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> PLAYERS_DO =
            new Parser.Rule<>();

    /** What a sentence says of "the player", with what changes it. */
    @Rule("608.2c")
    static final Parser.Rule<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> THE_PLAYER_DOES =
            new Parser.Rule<>();

    /** What a sentence says of each object of a kind, with what changes it. */
    @Rule("608.2c")
    static final Parser.Rule<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> OBJECTS_DO =
            new Parser.Rule<>();

    /** What a sentence says of all objects of a kind, with what changes it. */
    @Rule("608.2c")
    static final Parser.Rule<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> ALL_DO = new Parser.Rule<>();

    /**
     * More damage after the first portion, after "and": another portion, other recipients of the same damage, or the
     * subject of another clause. The words for a group are read once, and what follows them tells what the group is: a
     * verb makes it the subject of that clause, and anything else makes it one more group that is dealt the damage.
     */
    @Rule({"120.1", "608.2c"})
    static final Parser<Also> AND_DAMAGE = phrase("and")
            .then(Parser.anyOf(
                    PORTION.map(other -> Also.damage(first -> concat(List.of(first, other.map(List::of))))),
                    Words.ALL.then(also(References.EVERY_ONE, ALL_DO)),
                    opening("each")
                            .then(Parser.anyOf(
                                    phrase("other")
                                            .then(Parser.anyOf(
                                                    also(References.OTHER_PLAYER, PLAYERS_DO),
                                                    also(References.EVERY_OTHER_ONE, OBJECTS_DO))),
                                    also(References.EACH_BUT_OTHER, PLAYERS_DO),
                                    also(References.EVERY_ONE_BUT_OTHER, OBJECTS_DO))),
                    Words.TARGET.then(also(References.ONE_TARGET_PLAYER, PLAYERS_DO)),
                    opening("that")
                            .then(Parser.anyOf(
                                    also(References.THAT_PLAYER, PLAYERS_DO),
                                    also(References.THAT_CONTROLLER, PLAYERS_DO))),
                    opening("the")
                            .then(Parser.anyOf(
                                    also(References.THAT_PLAYER, THE_PLAYER_DOES),
                                    also(References.CONTROLLER_OF_THAT, PLAYERS_DO))),
                    also(References.ITS_CONTROLLER, PLAYERS_DO)));

    /** What a number of damage is dealt to: targets among which it is divided, or the recipients that are named. */
    @Rule({"120.1", "601.2d"})
    static final Parser<Function<Amount, Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>> DEALT = phrase(
                    "damage")
            .then(Parser.anyOf(
                    phrase("divided as you choose among any number of targets")
                            .thenReturn(total -> source -> scope -> List.of(new Effect.DealDamage(
                                    source.in(scope),
                                    new Damage.Divided(
                                            total,
                                            scope.target(new Target(
                                                    new Quantity.AnyNumber(), new TargetKind.AnyTarget())))))),
                    sequence(
                            phrase("to").then(References.RECIPIENT),
                            AND_DAMAGE.orElse(Also.NOTHING),
                            (recipient, also) -> amount -> source -> scope -> {
                                Phrase<List<Damage.To>> first =
                                        recipient.map(dealtTo -> List.of(new Damage.To(amount, dealtTo)));
                                Effect dealt = new Effect.DealDamage(
                                        source.in(scope),
                                        damage(also.damage().apply(first).in(scope)));
                                return prepend(dealt, also.clause().in(scope));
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
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> DAMAGE = phrase("deals")
            .then(Parser.anyOf(
                    sequence(Amounts.NUMBER, DEALT, (amount, dealt) -> dealt.apply(amount)),
                    COMPUTED_DAMAGE.map(damage -> source -> damage.apply(source).map(List::of))));

    @Rule({"701.12a", "701.12b"})
    static final Parser<Phrase<Effect>> EXCHANGE = opening("exchange control of those permanents")
            .thenReturn(scope -> new Effect.ExchangeControl(scope.both()));

    /**
     * What the controller chooses as the instruction is followed, after "choose", when a number in a word or in digits
     * does not come first: a color, a card name, or cards among those that the words before mentioned. "A card" begins
     * two of them, and is read once.
     */
    @Rule({"201.4", "608.2d"})
    static final Parser<Phrase<Effect>> CHOSEN_BUT_FIXED = Parser.<Phrase<Effect>>anyOf(
            phrase("a")
                    .then(Parser.<Phrase<Effect>>anyOf(
                            phrase("color").thenReturn(Phrase.of(new Effect.ChooseColor(new Selection.You()))),
                            phrase("card")
                                    .then(Parser.<Phrase<Effect>>anyOf(
                                            phrase("name")
                                                    .thenReturn(
                                                            Phrase.of(new Effect.ChooseCardName(new Selection.You()))),
                                            CardClauses.CARD_FROM_IT)),
                            CardClauses.DESCRIBED_CARD_FROM_IT)),
            phrase("an").then(CardClauses.CARDS_FROM_IT).map(cards -> cards.apply(Amount.of(1))),
            phrase("X").then(CardClauses.CARDS_FROM_IT).map(cards -> cards.apply(new Amount.X())));

    /** What the controller chooses as the instruction is followed, after "choose". */
    @Rule({"201.4", "608.2d"})
    static final Parser<Phrase<Effect>> CHOSEN = Parser.<Phrase<Effect>>anyOf(
            CHOSEN_BUT_FIXED,
            sequence(Amounts.FIXED, CardClauses.CARDS_FROM_IT, (amount, cards) -> cards.apply(amount)));

    /** A choice that the controller makes as the instruction is followed. */
    @Rule("608.2d")
    static final Parser<Phrase<List<Effect>>> CHOOSE =
            opening("choose").then(CHOSEN).map(Clauses::one);

    @Rule({"105.3", "608.2d"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> CHOSEN_COLOR = phrase("the color of your choice")
            .followedBy(Words.UNTIL_END_OF_TURN)
            .thenReturn(changed -> List.of(
                    new Effect.ChooseColor(new Selection.You()),
                    new Effect.Apply(
                            new Continuous.Modify(
                                    changed,
                                    List.of(new Modification.SetColors(Set.of(new ColorChoice.ChosenColor())))),
                            Duration.Fixed.UNTIL_END_OF_TURN)));

    /**
     * What follows protection from a quality when the controller chooses between it and protection from a color:
     * "protection from artifacts or from the color of your choice".
     */
    @Rule({"608.2d", "702.16a"})
    static final Parser<Function<KeywordAbility.Protection, Function<Selection.OfObjects, List<Effect>>>>
            OR_COLOR_OF_CHOICE = phrase("or from the color of your choice")
                    .followedBy(Words.UNTIL_END_OF_TURN)
                    .thenReturn(first -> changed -> List.of(new Effect.ChooseOne(
                            new Selection.You(),
                            List.of(
                                    List.of(protection(changed, first.quality())),
                                    List.of(
                                            new Effect.ChooseColor(new Selection.You()),
                                            protection(
                                                    changed,
                                                    new ObjectFilter.OfColor(new ColorChoice.ChosenColor())))))));

    /** The abilities that follow the first one of a list, and the words that say that they last for this turn. */
    @Rule({"611.2a", "613.1f"})
    static final Parser<Function<List<KeywordAbility>, List<Modification>>> MORE_ABILITIES_THIS_TURN =
            moreAbilitiesThisTurn(Keywords.KEYWORD);

    /**
     * The abilities that follow protection from a quality, and the words that say that they last for this turn. One
     * more quality that protection is from is an ability of the list: "protection from black and from red".
     */
    @Rule({"611.2a", "702.16g"})
    static final Parser<Function<List<KeywordAbility>, List<Modification>>> MORE_THAN_PROTECTION_THIS_TURN =
            moreAbilitiesThisTurn(Parser.anyOf(Keywords.FROM.map(List::of), Keywords.KEYWORD));

    /**
     * What follows "protection from" and a quality: the choice of a color instead, or the rest of a list of abilities
     * for this turn.
     */
    @Rule({"608.2d", "702.16a"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> PROTECTION_THIS_TURN = sequence(
            Keywords.FROM,
            Parser.<Function<KeywordAbility.Protection, Function<Selection.OfObjects, List<Effect>>>>anyOf(
                    OR_COLOR_OF_CHOICE,
                    MORE_THAN_PROTECTION_THIS_TURN.map(abilities -> first -> changed ->
                            List.of(thisTurn(abilities.apply(List.of(first))).apply(changed)))),
            (first, rest) -> rest.apply(first));

    /** Abilities for this turn of which the first is not protection, after "gains". */
    @Rule({"611.2a", "613.1f"})
    static final Parser<Function<Selection.OfObjects, List<Effect>>> OTHER_ABILITIES_THIS_TURN = sequence(
            Keywords.OTHER,
            MORE_ABILITIES_THIS_TURN,
            (first, abilities) ->
                    changed -> List.of(thisTurn(abilities.apply(first)).apply(changed)));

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

    /** Everything that objects do, or that happens to them, after their description. */
    @Rule("611.2a")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> OF_OBJECTS =
            ofObjects(ABILITIES_THIS_TURN.map(Clauses::thisTurn), true);

    /**
     * Everything that the object with the ability does, or that happens to it. A spell or ability can also be said to
     * have no effect.
     */
    @Rule({"101.3", "611.2a"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> OF_THIS = ofObjects(
            Parser.anyOf(
                    phrase("no effect").thenReturn(_ -> new Effect.HasNoEffect()),
                    ABILITIES_THIS_TURN.map(Clauses::thisTurn)),
            true);

    /**
     * Everything that objects do, or that happens to them, in words that do not begin with "can't", which other words
     * can follow where a sentence begins.
     */
    @Rule("611.2a")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> OF_OBJECTS_BUT_CANT =
            ofObjects(ABILITIES_THIS_TURN.map(Clauses::thisTurn), false);

    /** Everything that a spell does, or that happens to it, where the text of a spell begins with it. */
    @Rule({"101.3", "506.4", "611.2a"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> OF_THIS_SPELL = ofObjects(
            Parser.anyOf(
                    phrase("no effect").thenReturn(_ -> new Effect.HasNoEffect()),
                    ABILITIES_THIS_TURN.map(Clauses::thisTurn)),
            false);

    /** The text of an object that changes, after "change the". */
    @Rule({"611.2a", "612.2"})
    static final Parser<Phrase<List<Effect>>> TEXT_OF = phrase("text of")
            .then(References.TARGET_OBJECT)
            .followedBy(phrase("by replacing all instances of one color word with another"
                    + " or one basic land type with another"))
            .map(objects -> objects.map(changed -> List.of(new Effect.Apply(
                    new Continuous.Modify(
                            changed,
                            List.of(new Modification.ReplaceWord(Sets.set(WordKind.COLOR, WordKind.BASIC_LAND_TYPE)))),
                    Duration.Fixed.INDEFINITE))));

    /** Changing the target of a spell or ability, or the text of an object. */
    @Rule({"115.7", "612.2"})
    static final Parser<Phrase<List<Effect>>> CHANGE_TARGET_OR_TEXT = opening("change the")
            .then(anyOf(
                    phrase("target of")
                            .then(References.OBJECTS)
                            .map(objects -> objects.map(changed -> List.of(new Effect.ChangeTarget(changed)))),
                    TEXT_OF));

    @Rule("500.8")
    static final Parser<Phrase<List<Effect>>> PHASES = opening("after this main phase")
            .followedBy(",")
            .followedBy(phrase("there is an additional combat phase followed by an additional main phase"))
            .thenReturn(Phrase.of(List.of(new Effect.AddPhases(
                    PhaseReference.THIS_MAIN_PHASE, List.of(Phase.COMBAT, Phase.POSTCOMBAT_MAIN)))));

    /**
     * A player draws as many cards as another player has more in hand, after "if" and that player: "has more cards in
     * hand than you, draw cards equal to the difference".
     */
    @Rule({"121.1", "608.2c"})
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> HAS_MORE_CARDS = phrase(
                    "has more cards in hand than you, draw cards equal to the difference")
            .thenReturn(player -> player.map(target -> {
                var theirs = cardsInHand(target);
                var yours = cardsInHand(new Selection.You());
                var difference = new Amount.Sum(List.of(theirs, new Amount.Times(-1, yours)));
                return List.of(new Effect.If(
                        new Condition.Compare(theirs, Comparison.GREATER, yours),
                        List.of(new Effect.Draw(new Selection.You(), difference)),
                        List.of()));
            }));

    /** A target player, and the cards that "you" draw if that player has more of them in hand, after "if". */
    @Rule({"121.1", "608.2c"})
    static final Parser<Phrase<List<Effect>>> DIFFERENCE =
            sequence(References.TARGET_PLAYERS, HAS_MORE_CARDS, Clauses::said);

    /** Permanents become creatures, and keep their other types, after "all" or "each" and what they are. */
    @Rule({"205.1b", "613.1d", "613.4b"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> ANIMATED = sequence(
            phrase("become")
                    .then(Changes.CREATURE)
                    .followedBy(phrase("until end of turn"))
                    .followedBy("."),
            Nouns.THEYRE_STILL,
            (changes, _) -> objects -> objects.map(changed -> List.of(
                    new Effect.Apply(new Continuous.Modify(changed, changes), Duration.Fixed.UNTIL_END_OF_TURN))));

    /**
     * The player with the lowest life total gains control of an object, after "the player". The sentence after it says
     * who chooses among players that are tied, and it repeats what that player gains control of.
     */
    @Rule({"119.1", "608.2d", "611.2a"})
    static final Parser<Phrase<List<Effect>>> LOWEST_LIFE = sequence(
            phrase("with the lowest life total gains control of")
                    .then(References.THIS_OBJECT)
                    .followedBy("."),
            phrase("If two or more players are tied for lowest life total, you choose one of them,"
                            + " and that player gains control of")
                    .then(References.THIS_OBJECT),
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

    /** Everything that other players do, may do, or get, after their description. */
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> OF_PLAYERS =
            thirdPerson(THEIR_ACTION);

    /** Everything that "the player" does, may do, or gets. */
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> OF_THE_PLAYER =
            thirdPerson(THE_PLAYERS_ACTION);

    /** What "you" do, when the text says "you": "you draw a card and you lose 1 life". */
    static final Parser<Phrase<List<Effect>>> YOU_ACT = actions(YOUR_ACTION)
            .map(actions -> sameSubject(
                    Phrase.of(new Selection.You()),
                    actions.stream().map(Clauses::single).toList()));

    /**
     * A cost, with the verb that an effect uses for it. Life is paid with the words of a cost, which can begin with a
     * capital letter like the other actions of a cost; mana is not.
     */
    static final Parser<Phrase<Cost>> PAID = anyOf(
            phrase("pay")
                    .then(anyOf(Costs.MANA, Costs.LIFE.map(life -> new Cost(List.of(life)))))
                    .map(Phrase::of),
            phrase("Pay").then(Costs.LIFE).map(life -> Phrase.of(new Cost(List.of(life)))));

    /** A cost, with the verb that an effect uses for it: "pay", or the action that pays it. */
    static final Parser<Phrase<Cost>> PAYMENT =
            anyOf(PAID, Costs.NOT_PAYING.map(component -> component.map(part -> new Cost(List.of(part)))));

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

    /** What "you" pay, or what is true of "you", after "unless". */
    @Rule({"118.12a", "608.2c"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_YOU =
            phrase("you").then(anyOf(UNLESS_YOU_PAY, Conditions.OF_YOU.map(Clauses::unlessTrue)));

    /** What other players discard, or what is true of something else than "you", after "unless". */
    @Rule({"118.12a", "608.2c"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS_OTHERS =
            anyOf(UNLESS_THEY_DISCARD, Conditions.OF_OTHERS.map(Clauses::unlessTrue));

    /**
     * What follows effects that happen unless a player pays, or unless something is true, as in "unless an opponent was
     * dealt damage". What "you" pay and what is true of "you" both follow that word, which is read once.
     */
    @Rule({"118.12a", "608.2c"})
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> UNLESS =
            phrase("unless").then(Parser.anyOf(UNLESS_YOU, UNLESS_ITS_CONTROLLER_PAYS, UNLESS_OTHERS));

    /**
     * Countering a spell or ability, which its controller can stop by paying: "its" is then said of what is countered,
     * whatever else the text mentioned. Anything else that "unless" begins changes the instruction as it changes
     * others.
     */
    @Rule({"118.12a", "701.6a"})
    static final Parser<Phrase<List<Effect>>> COUNTER_SPELL = sequence(
            opening("counter").then(References.OBJECTS),
            phrase("unless")
                    .then(Parser.<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>anyOf(
                            phrase("its controller pays")
                                    .then(Costs.MANA)
                                    .map(cost -> objects -> objects.map(spell -> List.of(unless(
                                            new Selection.ControllerOf(spell),
                                            cost,
                                            List.of(new Effect.Counter(spell)))))),
                            anyOf(UNLESS_YOU, UNLESS_OTHERS)
                                    .map(change -> objects -> change.apply(countering(objects)))))
                    .orElse(Clauses::countering),
            (objects, rest) -> rest.apply(objects));

    /** What "reveal" is said of besides the hand: cards that were found, or cards from the top of a library. */
    @Rule("701.20a")
    static final Parser<Function<Selection.OfPlayers, Phrase<Effect>>> REVEALED = Parser.<Phrase<Effect>>anyOf(
                    CardClauses.REVEAL_FOUND, CardClauses.REVEAL_TOP, CardClauses.REVEAL_UNTIL)
            .map(effect -> _ -> effect);

    /**
     * Permanents that a player chooses to pay a cost with, or objects that an effect acts on, when they are not the
     * object with the ability. A number begins both, "two untapped creatures you control" and "two target creatures",
     * and is read once.
     */
    @Rule({"115.1", "118.3"})
    static final Parser<Touched> TOUCHED = Parser.anyOf(
            Words.ARTICLE
                    .then(Nouns.PERMANENT)
                    .map(filter -> Touched.paid(Costs.chosen(Amount.of(1), filter, Zone.BATTLEFIELD))),
            phrase("another")
                    .then(Nouns.PERMANENT)
                    .map(filter -> Touched.paid(Costs.another(filter, Zone.BATTLEFIELD))),
            sequence(
                    Amounts.NUMBER,
                    Parser.<Function<Amount, Touched>>anyOf(
                            References.TARGETS_AFTER_NUMBER.map(
                                    targets -> amount -> Touched.affected(targets.apply(amount))),
                            Nouns.PERMANENT.map(
                                    filter -> amount -> Touched.paid(Costs.chosen(amount, filter, Zone.BATTLEFIELD)))),
                    (amount, rest) -> rest.apply(amount)),
            anyOf(
                            sequence(
                                    References.UP_TO.followedBy(Words.TARGET_WITHIN),
                                    References.TARGETED,
                                    (quantity, targeted) -> targeted.apply(quantity)),
                            References.POINTED,
                            opening("the").then(References.THE_EXILED).map(Phrase::of),
                            Words.ALL.then(References.ALL),
                            References.IT)
                    .map(Touched::affected));

    /**
     * Tapping: permanents that a player chooses, as a cost, or objects, as an effect, which the controller can also
     * choose to untap.
     */
    @Rule({"118.3", "608.2d", "701.26a"})
    static final Parser<Act> TAP = opening("tap")
            .then(Parser.anyOf(
                    phrase("or untap")
                            .then(References.OBJECTS)
                            .map(objects -> Act.effect(objects.map(tapped -> new Effect.ChooseOne(
                                    new Selection.You(),
                                    List.of(List.of(new Effect.Tap(tapped)), List.of(new Effect.Untap(tapped))))))),
                    References.THIS_OBJECT.map(object -> Act.effect(object.map(Effect.Tap::new))),
                    TOUCHED.map(touched -> new Act(
                            touched.paid().map(objects -> objects.map(CostComponent.Tap::new)),
                            touched.affected().map(objects -> one(objects.map(Effect.Tap::new))),
                            false))));

    /** The counters that are removed and what they are removed from, after the words that say how many. */
    @Rule({"118.3", "122.1"})
    static final Parser<Function<Removed, Act>> COUNTERS_FROM = sequence(
            Counters.KIND.optional().followedBy(Counters.WORD).followedBy(phrase("from")),
            Parser.anyOf(
                    References.THIS_OBJECT.map(object -> new Touched(Optional.of(object), Optional.of(object))),
                    phrase("them").thenReturn(Touched.affected(Scope::them)),
                    TOUCHED),
            (kind, from) -> amount -> new Act(
                    from.paid()
                            .map(objects -> objects.map(paid -> new CostComponent.RemoveCounters(
                                    paid, amount, kind.orElse(new CounterKind.AnyKind())))),
                    kind.flatMap(removed -> from.affected()
                            .map(objects -> one(
                                    objects.map(affected -> new Effect.RemoveCounters(affected, amount, removed))))),
                    false));

    /**
     * Removing counters. As a cost, they can be of any kind, and come from permanents that the player chooses; as an
     * effect, they are of a kind, and can be the counters that the condition of the ability is about.
     */
    @Rule({"118.3", "122.1"})
    static final Parser<Act> REMOVE = opening("remove")
            .then(anyOf(
                    Words.ALL_WITHIN.then(anyOf(
                            THEM_FROM.map(Act::effect),
                            COUNTERS_FROM.map(counters -> counters.apply(new Removed.All())))),
                    sequence(
                            Parser.<Removed>anyOf(phrase("a").thenReturn(Amount.of(1)), Amounts.NUMBER),
                            COUNTERS_FROM,
                            (amount, counters) -> counters.apply(amount))));

    /**
     * Exiling: the top cards of the library, as a cost, or objects, as an effect, with what is attached to them if the
     * text says so. "All" and "the" are read once.
     */
    @Rule({"118.3", "406.1"})
    static final Parser<Act> EXILE = opening("exile")
            .then(Parser.anyOf(
                    phrase("them")
                            .<Phrase<Effect>>thenReturn(scope -> new Effect.Exile(scope.them()))
                            .map(Act::effect),
                    Words.ALL.then(ALL_TO_EXILE).map(Act::effects),
                    opening("the")
                            .then(Parser.anyOf(
                                    phrase("top")
                                            .then(Amounts.NUMBER)
                                            .followedBy(phrase("cards of your library"))
                                            .map(amount -> Act.cost(new CostComponent.Exile(new Selection.Top(
                                                    amount, new PlayerZone.Library(new Selection.You()))))),
                                    sequence(
                                            References.THE_EXILED.map(Phrase::of),
                                            AND_ATTACHED.optional(),
                                            (objects, attached) -> Act.effect(exiled(objects, attached))))),
                    sequence(
                            anyOf(
                                    References.UP_TO_OBJECTS,
                                    References.NUMBERED_TARGETS,
                                    References.ONE_CHOSEN,
                                    References.POINTED,
                                    References.NAMED,
                                    References.THIS_WORD,
                                    References.IT),
                            AND_ATTACHED.optional(),
                            (objects, attached) -> Act.effect(exiled(objects, attached)))));

    /**
     * Sacrificing: the object with the ability or permanents that the player chooses, as a cost or as an effect.
     * "Another" is only said of a cost, and "it", "all" and "of their choice" only of an effect.
     */
    @Rule({"118.3", "701.21a"})
    static final Parser<Act> SACRIFICE = opening("sacrifice")
            .then(Parser.anyOf(
                    References.THIS_OBJECT.map(object -> new Act(
                            Optional.of(object.map(CostComponent.Sacrifice::new)),
                            Optional.of(one(object.map(Clauses::sacrificed))),
                            false)),
                    phrase("it")
                            .<Phrase<Selection.OfObjects>>thenReturn(Scope::it)
                            .map(object -> Act.effect(object.map(Clauses::sacrificed))),
                    Words.ALL_WITHIN
                            .then(Nouns.PERMANENT)
                            .map(filter -> Act.effect(
                                    Phrase.of(sacrificed(new Selection.Every(new Objects(Zone.BATTLEFIELD, filter)))))),
                    phrase("another")
                            .then(Nouns.PERMANENT)
                            .map(filter ->
                                    Act.cost(new CostComponent.Sacrifice(Costs.another(filter, Zone.BATTLEFIELD)))),
                    sequence(
                            Costs.QUANTITY,
                            Nouns.PERMANENT,
                            phrase("of their choice").optional(),
                            (quantity, filter, theirs) -> new Act(
                                    theirs.isPresent()
                                            ? Optional.empty()
                                            : Optional.of(Phrase.of(new CostComponent.Sacrifice(
                                                    Costs.chosen(quantity, filter, Zone.BATTLEFIELD)))),
                                    Optional.of(one(sacrifice(quantity, filter).apply(new Selection.You()))),
                                    true))));

    /** What is discarded, after "a" or "an" and the word "card", or after a number and the word "cards". */
    static final Parser<Function<Amount, Act>> ONE_CARD = cardsToDiscard("card");

    static final Parser<Function<Amount, Act>> SEVERAL_CARDS = cardsToDiscard("cards");

    /**
     * Discarding: this card or cards of a kind that the player chooses, as a cost, or a number of cards, as an effect,
     * which can be counted. "A card" and "two cards" are both.
     */
    @Rule({"118.3", "701.9a"})
    static final Parser<Act> DISCARD = opening("discard")
            .then(Parser.anyOf(
                    phrase("this card").thenReturn(Act.cost(new CostComponent.Discard(new Selection.This()))),
                    phrase("another")
                            .then(Nouns.CARD)
                            .map(cards -> Act.cost(new CostComponent.Discard(Costs.another(cards, YOUR_HAND)))),
                    phrase("a").then(ONE_CARD).map(cards -> cards.apply(Amount.of(1))),
                    phrase("an")
                            .then(Parser.anyOf(
                                    phrase("additional card")
                                            .then(Amounts.FOR_EACH.optional())
                                            .map(count -> discarded(count.map(each -> Amounts.times(Amount.of(1), each))
                                                    .orElse(Amount.of(1)))),
                                    ONE_CARD.map(cards -> cards.apply(Amount.of(1))))),
                    sequence(Amounts.NUMBER, SEVERAL_CARDS, (amount, cards) -> cards.apply(amount))))
            .suchThat(act -> act.cost().isPresent() || act.effects().isPresent(), "cards to discard");

    /** Paying life, which is only a cost. */
    @Rule({"118.3", "119.4"})
    static final Parser<Act> PAY = opening("pay").then(Costs.LIFE).map(Act::cost);

    /**
     * A verb that can begin a cost and an instruction, with its object. It is read once, and the words after it tell
     * which of the two it is.
     */
    @Rule({"118.3", "608.2c"})
    static final Parser<Act> ACT = anyOf(TAP, EXILE, REMOVE, SACRIFICE, DISCARD);

    /** A verb that can begin a cost, with its object: it can also be an instruction, unless it is "pay". */
    @Rule("118.3")
    static final Parser<Act> ACT_OR_PAY = anyOf(ACT, PAY);

    /** An act where only an instruction can be: a form that only a cost has is not read. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> ACTION = ACT.suchThat(
                    act -> act.effects().isPresent(), "an instruction")
            .map(act -> act.effects().orElseThrow());

    /** What the controller is told to do by a verb that does not begin a cost, and that players are not told. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> COMMAND = anyOf(
            Parser.anyOf(
                            DESTROY,
                            ATTACHMENT,
                            opening("untap")
                                    .then(anyOf(
                                            opening("it").<Phrase<Selection.OfObjects>>thenReturn(Scope::permanent),
                                            References.OBJECTS_OR_CHOSEN))
                                    .map(objects -> objects.<Effect>map(Effect.Untap::new)),
                            REGENERATE,
                            RETURN,
                            DISTRIBUTE,
                            CardClauses.SEARCH,
                            CardClauses.LOOK,
                            EXCHANGE,
                            CAST_COPY)
                    .map(Clauses::one),
            COUNTER_SPELL,
            PUT,
            DamageClauses.PREVENT,
            Processes.FLIPS_UNTIL,
            CREATE,
            ManaClauses.ADD.map(Phrase::of),
            THIS_TURN,
            PHASES,
            CHANGE_TARGET_OR_TEXT);

    /**
     * What the controller is told to do as a player, by a verb that other players are told as well: "draw a card". What
     * only the controller is told follows the same verb. "Discard" and "sacrifice" are not among them: they can begin a
     * cost.
     */
    @Rule("608.2c")
    static final Parser<Told> YOURS = told(Words::opening, Map.of("reveal", REVEALED), Set.of("discard", "sacrifice"));

    static final Parser<Phrase<List<Effect>>> YOUR_COMMAND =
            YOURS.map(told -> one(told.action().apply(new Selection.You())));

    /** The cards that "you" draw if a target player has more of them in hand, within a sentence. */
    @Rule({"121.1", "608.2c"})
    static final Parser<Phrase<List<Effect>>> IF_DIFFERENCE = phrase("if").then(DIFFERENCE);

    /**
     * What the controller is told to do, by the verb that the instruction begins with. Each verb is read once, and what
     * can follow it is a choice among the words after it. "Choose" is not among them: it also begins the modes of a
     * spell or ability.
     */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> IMPERATIVE_BUT_CHOOSE =
            anyOf(COMMAND, ACTION, YOUR_COMMAND, IF_DIFFERENCE);

    /** What the controller is told to do, by the verb that the instruction begins with. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> IMPERATIVE = anyOf(IMPERATIVE_BUT_CHOOSE, CHOOSE);

    /** What is said of a player or of a spell that the words before mentioned, after "that". */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> ABOUT_THAT = Parser.anyOf(
            sequence(References.THAT_PLAYER, OF_PLAYERS, Clauses::said),
            sequence(References.CONTROLLER_OF_THAT, OF_PLAYERS, Clauses::said),
            phrase("spell")
                    .then(Parser.<Phrase<List<Effect>>>anyOf(
                            phrase("or ability's controller")
                                    .then(OF_PLAYERS)
                                    .map(clause ->
                                            clause.apply(scope -> new Selection.ControllerOf(scope.spellOrAbility()))),
                            OF_OBJECTS.map(clause -> clause.apply(Scope::that)))));

    /** What is said of a player or of the cards that the words before mentioned, after "the". */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> ABOUT_THE = Parser.anyOf(
            phrase("player")
                    .then(Parser.anyOf(LOWEST_LIFE, OF_THE_PLAYER.map(clause -> clause.apply(Scope::thatPlayer)))),
            sequence(References.CONTROLLER_OF_THAT, OF_PLAYERS, Clauses::said),
            sequence(References.THE_EXILED.map(Phrase::of), OF_OBJECTS, Clauses::said),
            DamageClauses.NEXT_TIME);

    /**
     * What is said of objects or of players in the third person, by the word that their description begins with. That
     * word is read once, and what follows it tells whether players or objects are meant: "target player draws" and
     * "target creature gets". Other sentences that begin with the same word follow it as well. Not among them: what
     * "it", "that", "the" and the object with the ability begin, which other words can follow where a sentence begins.
     */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> ABOUT_OTHERS = Parser.anyOf(
            Words.TARGET.then(Parser.anyOf(
                    sequence(References.ONE_TARGET_PLAYER, OF_PLAYERS, Clauses::said),
                    sequence(References.ONE_TARGET_OBJECT, OF_OBJECTS, Clauses::said))),
            opening("each")
                    .then(Parser.anyOf(
                            phrase("other")
                                    .then(Parser.anyOf(
                                            sequence(References.OTHER_PLAYER, OF_PLAYERS, Clauses::said),
                                            sequence(
                                                    References.EVERY_OTHER_ONE,
                                                    anyOf(OF_OBJECTS, ANIMATED),
                                                    Clauses::said))),
                            sequence(References.EACH_BUT_OTHER, OF_PLAYERS, Clauses::said),
                            sequence(References.EVERY_ONE_BUT_OTHER, anyOf(OF_OBJECTS, ANIMATED), Clauses::said))),
            sequence(References.ITS_CONTROLLER, OF_PLAYERS, Clauses::said),
            Words.ALL.then(Parser.anyOf(
                    DamageClauses.REDIRECTED,
                    sequence(References.ALL, anyOf(OF_OBJECTS, MUST_BLOCK, ANIMATED), Clauses::said))),
            phrase("X")
                    .then(Parser.anyOf(
                            X_IS.map(Clauses::one),
                            sequence(
                                    References.TARGETS_AFTER_NUMBER,
                                    OF_OBJECTS,
                                    (targets, clause) -> clause.apply(targets.apply(new Amount.X()))))),
            sequence(
                    Amounts.FIXED,
                    References.TARGETS_AFTER_NUMBER,
                    OF_OBJECTS,
                    (amount, targets, clause) -> clause.apply(targets.apply(amount))),
            sequence(
                    sequence(
                            References.UP_TO.followedBy(Words.TARGET_WITHIN),
                            References.TARGETED,
                            (quantity, targeted) -> targeted.apply(quantity)),
                    OF_OBJECTS,
                    Clauses::said),
            sequence(References.ATTACHED_OBJECT, OF_OBJECTS, Clauses::said),
            GROUP_CHANGE.map(Clauses::one));

    /** What is said of objects or of players in the third person, or of the object with the ability. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> ABOUT = anyOf(
            ABOUT_OTHERS,
            opening("that").then(anyOf(ABOUT_THAT, sequence(References.THAT_ONE_BUT_SPELL, OF_OBJECTS, Clauses::said))),
            opening("the").then(ABOUT_THE),
            sequence(References.IT, OF_OBJECTS, Clauses::said),
            sequence(References.THIS_OBJECT, OF_THIS, Clauses::said));

    /** What "you" do when the text says "you" and not "you may": a choice, control of a player, or plain actions. */
    static final Parser<Phrase<List<Effect>>> YOU = Parser.anyOf(
            phrase("choose")
                    .then(sequence(
                            Costs.QUANTITY, CardClauses.CARDS_FROM_IT, (quantity, cards) -> cards.apply(quantity)))
                    .map(Clauses::one),
            CONTROL_PLAYER.map(Clauses::one),
            YOU_ACT);

    /** One instruction that does not begin with "you". */
    static final Parser<Phrase<List<Effect>>> NOT_YOU = anyOf(IMPERATIVE, ABOUT);

    /** One instruction. */
    static final Parser<Phrase<List<Effect>>> SIMPLE = anyOf(
            NOT_YOU, opening("you").then(anyOf(phrase("may").then(LAND_PLAYS).map(Clauses::one), YOU)));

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
            (players, action) -> sameSubject(players, List.of(single(action))));

    /**
     * What a player may do, after "you may". "May" governs every action that follows it without a subject of its own:
     * "you may search your library for a card, put that card onto the battlefield, then shuffle" is one choice.
     */
    @Rule({"608.2d", "603.5"})
    static final Parser<Phrase<List<Effect>>> MAY = sequence(
            anyOf(HAVE, SIMPLE),
            JOINT.then(SIMPLE).zeroOrMore(),
            (first, others) ->
                    concat(prepend(first, others)).map(all -> List.of(new Effect.May(new Selection.You(), all))));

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

    /** What changes the instruction before it: a cost or a condition that stops it, or the moment when it happens. */
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> MODIFIER = anyOf(UNLESS, ONLY_IF, DELAYED);

    /** What a sentence says of players after damage, "and" and their description. */
    @Rule("608.2c")
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> AND_PLAYERS_DO =
            PLAYERS_DO.definedAs(changed(OF_PLAYERS));

    /** What a sentence says of "the player" after damage and "and". */
    @Rule("608.2c")
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> AND_THE_PLAYER_DOES =
            THE_PLAYER_DOES.definedAs(changed(anyOf(LOWEST_LIFE.map(effects -> _ -> effects), OF_THE_PLAYER)));

    /** What a sentence says of each object of a kind after damage and "and". */
    @Rule("608.2c")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> AND_OBJECTS_DO =
            OBJECTS_DO.definedAs(changed(anyOf(OF_OBJECTS, ANIMATED)));

    /** What a sentence says of all objects of a kind after damage and "and". */
    @Rule("608.2c")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> AND_ALL_DO =
            ALL_DO.definedAs(changed(anyOf(OF_OBJECTS, MUST_BLOCK, ANIMATED)));

    /** What "you" do or may do, after that word, as one instruction with what changes it. */
    static final Parser<Phrase<List<Effect>>> YOU_CLAUSE = opening("you")
            .then(anyOf(
                    phrase("may")
                            .then(anyOf(
                                    MAY,
                                    LAND_PLAYS
                                            .map(Clauses::one)
                                            .optionallyFollowedBy(
                                                    MODIFIER, (effects, change) -> change.apply(effects)))),
                    Processes.COIN_FLIPS,
                    YOU.optionallyFollowedBy(MODIFIER, (effects, change) -> change.apply(effects))));

    /** A choice that the controller makes, and what changes it. */
    static final Parser<Phrase<List<Effect>>> CHOICE =
            CHOOSE.optionallyFollowedBy(MODIFIER, (effects, change) -> change.apply(effects));

    /** One instruction and what changes it, when it begins neither with "choose" nor with a verb of a cost. */
    static final Parser<Phrase<List<Effect>>> CLAUSE_BUT_ACT_OR_CHOOSE = anyOf(
            YOU_CLAUSE,
            anyOf(COMMAND, YOUR_COMMAND, IF_DIFFERENCE, ABOUT)
                    .optionallyFollowedBy(MODIFIER, (effects, change) -> change.apply(effects)));

    /** One instruction and what changes it, when it does not begin with a verb that can also begin a cost. */
    static final Parser<Phrase<List<Effect>>> CLAUSE_BUT_ACT = anyOf(CLAUSE_BUT_ACT_OR_CHOOSE, CHOICE);

    /**
     * One instruction and what changes it, or what "you" may do, when it does not begin with "choose". "You" is read
     * once: "may" follows it, or what "you" do.
     */
    static final Parser<Phrase<List<Effect>>> CLAUSE_BUT_CHOOSE = anyOf(
            CLAUSE_BUT_ACT_OR_CHOOSE,
            ACTION.optionallyFollowedBy(MODIFIER, (effects, change) -> change.apply(effects)));

    /** One instruction and what changes it, or what "you" may do. */
    static final Parser<Phrase<List<Effect>>> CLAUSE = anyOf(CLAUSE_BUT_CHOOSE, CHOICE);

    /** The instructions that follow the first ones of a sentence, up to the period. */
    @Rule("608.2c")
    static final Parser<List<Phrase<List<Effect>>>> ENDING =
            JOINT.then(CLAUSE).zeroOrMore().followedBy(string("."));

    /**
     * The rest of a sentence after its first instruction, which is read before it: what changes that instruction, and
     * the instructions that follow it, up to the period.
     */
    @Rule("608.2c")
    static final Parser<Rest> REST_OF_SENTENCE =
            Parser.<Optional<UnaryOperator<Phrase<List<Effect>>>>, List<Phrase<List<Effect>>>, Rest>sequence(
                            MODIFIER.optional(), JOINT.then(CLAUSE).zeroOrMore(), Rest::new)
                    .followedBy(string("."));

    /** One or more instructions that do not begin with "choose". */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> SENTENCE_BUT_CHOOSE =
            sequence(anyOf(phrase("Then").then(CLAUSE), CLAUSE_BUT_CHOOSE), ENDING, Clauses::inOrder);

    /**
     * One or more instructions, where a sentence cannot be a cost: after a condition, as in "If you do, sacrifice a
     * creature." "Then" says only that they are followed in order, which they always are.
     */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> SENTENCE =
            anyOf(SENTENCE_BUT_CHOOSE, sequence(CHOOSE, REST_OF_SENTENCE, (first, rest) -> rest.after(first)));

    /** What an object that the words before mentioned was like, after its description: "was nonbasic". */
    @Rule("608.2h")
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<Condition>>> WAS = phrase("was")
            .then(Nouns.ADJECTIVE)
            .map(quality -> object -> object.map(that -> new Condition.Matches(that, quality)));

    /** What these instructions made a player discard, after the player: "discards an artifact card this way". */
    @Rule({"608.2c", "608.2i"})
    static final Parser<Function<Phrase<Selection.OfPlayers>, Phrase<Condition>>> DISCARDED = phrase("discards")
            .then(Words.ARTICLE)
            .then(Nouns.CARD.followedBy(phrase("this way")))
            .map(cards -> players -> players.map(
                    player -> new Condition.Happened(new EventPattern.Discard(player, cards), Period.THIS_WAY)));

    /** A sentence that is followed only if something is true by then, after "If" and what must be true. */
    @Rule("608.2c")
    static final Parser<Function<Phrase<Condition>, Step>> THEN = string(",")
            .then(SENTENCE)
            .map(effects -> condition -> Step.saying(new Sentence.Plain(ifTrue(condition, effects))));

    /** Other mana that an ability adds if something is true, after "If" and what must be true. */
    @Rule({"106.4", "608.2c"})
    static final Parser<Function<Condition, Step>> OTHER_MANA = string(",")
            .then(ManaClauses.INSTEAD)
            .map(instead -> condition -> Step.altering(effects -> effects.map(instead.apply(condition))));

    /**
     * What follows damage, of which twice as much is dealt if the card that ended a revealing is of a kind, after "If
     * the revealed".
     */
    @Rule({"120.1", "608.2c"})
    static final Parser<Step> DOUBLED = sequence(
            Nouns.CARD,
            phrase("was").then(Words.ARTICLE).then(Types.SUBTYPE_NOUN).followedBy(","),
            References.THIS
                    .followedBy(phrase("deals double that damage instead"))
                    .followedBy("."),
            (cards, subtype, _) -> Step.altering(usual -> instead(usual, scope -> {
                var condition = new Condition.Matches(scope.lastRevealed(cards), new ObjectFilter.OfSubtype(subtype));
                return effects -> doubled(effects, condition);
            })));

    /**
     * What follows damage to an object, and deals other damage to it if it is of a kind, after "If it's", the kind and
     * a comma: "this spell deals 4 damage to it instead". "It" is what the sentence before deals damage to.
     */
    @Rule({"120.1", "608.2c"})
    static final Parser<Function<ObjectFilter, Step>> OTHER_DAMAGE = sequence(
            References.THIS_OBJECT.followedBy(phrase("deals")),
            Amounts.NUMBER.followedBy(phrase("damage to it instead")).followedBy("."),
            (source, amount) -> kind -> Step.altering(usual -> scope -> {
                var first = usual.in(scope);
                return List.of(otherDamage(first, kind, source.in(scope), amount));
            }));

    /**
     * What follows "If it's a" and a kind of permanents or of cards: other damage to a permanent of that kind, or what
     * happens to a card that was found if it is of that kind. The kind is read once, and tells which it is.
     */
    @Rule("608.2c")
    static final Parser<Step> IF_ITS_A = sequence(
                    Nouns.PERMANENT_OR_CARD.followedBy(","),
                    Parser.<Function<Nouns.Group, Optional<Step>>>anyOf(
                            OTHER_DAMAGE.map(damage -> kind -> Optional.of(kind)
                                    .filter(group -> group.described() == Nouns.Described.PERMANENTS)
                                    .map(group -> damage.apply(group.filter()))),
                            CardClauses.DEPENDING_ON_TYPE.map(sorted -> kind -> Optional.of(kind)
                                    .filter(group -> group.described() == Nouns.Described.CARDS)
                                    .map(group -> Step.saying(new Sentence.Plain(sorted.apply(group.filter())))))),
                    (kind, rest) -> rest.apply(kind))
            .suchThat(Optional::isPresent, "what depends on the kind")
            .map(Optional::orElseThrow);

    /** What "that" begins after "If": what must be true of a player or an object, or a spell that is exiled instead. */
    @Rule({"608.2c", "614.1a", "701.6a"})
    static final Parser<Step> IF_THAT = Parser.anyOf(
            sequence(
                    Parser.<Phrase<Condition>>anyOf(
                            sequence(
                                    References.THAT_PLAYER,
                                    DISCARDED,
                                    (players, discarded) -> discarded.apply(players)),
                            sequence(
                                    References.CONTROLLER_OF_THAT,
                                    DISCARDED,
                                    (players, discarded) -> discarded.apply(players)),
                            sequence(References.THAT_ONE_BUT_SPELL, WAS, (object, was) -> was.apply(object))),
                    THEN,
                    (condition, then) -> then.apply(condition)),
            phrase("spell")
                    .then(Parser.anyOf(
                            sequence(
                                    Parser.<Phrase<Condition>>anyOf(
                                            phrase("or ability's controller")
                                                    .then(DISCARDED)
                                                    .map(discarded -> discarded.apply(scope ->
                                                            new Selection.ControllerOf(scope.spellOrAbility()))),
                                            WAS.map(was -> was.apply(Scope::that))),
                                    THEN,
                                    (condition, then) -> then.apply(condition)),
                            EXILE_INSTEAD.thenReturn(Step.altering(Clauses::exiledInstead)))));

    /**
     * What "you" begins after "If": what the sentence before offered or told the player to pay, what the player had in
     * hand, coin flips, or what must be true for other mana.
     */
    @Rule({"118.12", "608.2c", "705.2"})
    static final Parser<Step> IF_YOU = Parser.anyOf(
            sequence(
                    phrase("do")
                            .then(phrase("and").then(CardClauses.GUESSED).optional())
                            .followedBy(","),
                    SENTENCE,
                    Clauses::ifYouDo),
            phrase("can't").followedBy(",").then(SENTENCE).map(Clauses::ifYouCant),
            phrase("had a card in hand").followedBy(",").then(SENTENCE).map(Clauses::ifHadACard),
            sequence(
                    Processes.FLIPS.followedBy(","),
                    SENTENCE,
                    (condition, effects) -> Step.saying(new Sentence.Plain(ifFlipped(condition, effects)))),
            sequence(Conditions.OF_YOU, OTHER_MANA, (condition, mana) -> mana.apply(condition)));

    /**
     * What "If" begins where a sentence begins. The word is read once, and what follows it tells what the sentence is:
     * one that is followed only if something is true, or one about the sentence before it, which it gives another
     * meaning. "Sacrifice a creature. If you can't, …" makes the sacrifice a cost, and "If it's an artifact creature,
     * this spell deals 4 damage to it instead" changes the damage before it.
     */
    @Rule("608.2c")
    static final Parser<Step> IF = phrase("If")
            .then(Parser.anyOf(
                    Words.TARGET.then(sequence(
                            References.ONE_TARGET_PLAYER,
                            Parser.<Function<Phrase<Selection.OfPlayers>, Step>>anyOf(
                                    sequence(
                                            DISCARDED,
                                            THEN,
                                            (discarded, then) -> player -> then.apply(discarded.apply(player))),
                                    sequence(
                                            HAS_MORE_CARDS,
                                            REST_OF_SENTENCE,
                                            (draw, rest) -> player ->
                                                    Step.saying(new Sentence.Plain(rest.after(draw.apply(player)))))),
                            (player, rest) -> rest.apply(player))),
                    opening("that").then(IF_THAT),
                    opening("the")
                            .then(Parser.anyOf(
                                    sequence(
                                            References.THE_PLAYERS,
                                            DISCARDED,
                                            THEN,
                                            (players, discarded, then) -> then.apply(discarded.apply(players))),
                                    phrase("revealed").then(DOUBLED))),
                    sequence(
                            anyOf(opening("each").then(References.EACH_OF), References.ITS_CONTROLLER),
                            DISCARDED,
                            THEN,
                            (players, discarded, then) -> then.apply(discarded.apply(players))),
                    phrase("it's")
                            .then(Parser.anyOf(
                                    sequence(
                                            Conditions.YOUR_TURN,
                                            OTHER_MANA,
                                            (condition, mana) -> mana.apply(condition)),
                                    Words.ARTICLE.then(IF_ITS_A))),
                    phrase("you").then(IF_YOU),
                    sequence(Conditions.OF_OTHERS_BUT_ITS, OTHER_MANA, (condition, mana) -> mana.apply(condition))));

    /** What a sentence says about the destruction before it, after the words for what was destroyed and "can't". */
    @Rule({"608.2c", "701.19c"})
    static final Parser<Step> BE_REGENERATED =
            phrase("be regenerated").followedBy(".").thenReturn(Step.altering(Clauses::withoutRegeneration));

    static final Parser<Step> NO_REGENERATION = phrase("can't").then(BE_REGENERATED);

    /**
     * The rest of a sentence about objects, after the words for them. "Can't" is read once: the objects can't block, or
     * they are what the sentence before destroyed, and can't be regenerated.
     */
    @Rule({"608.2c", "701.19c"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Step>> SAID_OF_OBJECTS = Parser.anyOf(
            phrase("can't")
                    .then(Parser.<Function<Phrase<Selection.OfObjects>, Step>>anyOf(
                            BE_REGENERATED.map(step -> _ -> step),
                            sequence(
                                    BLOCK,
                                    REST_OF_SENTENCE,
                                    (effect, rest) -> objects -> Step.saying(new Sentence.Plain(
                                            rest.after(objects.map(effect).map(List::of))))))),
            sequence(
                    OF_OBJECTS_BUT_CANT,
                    REST_OF_SENTENCE,
                    (clause, rest) -> objects -> Step.saying(new Sentence.Plain(rest.after(clause.apply(objects))))));

    /**
     * A sentence that begins with "it", "that" or "the", or with other words for what was destroyed. The subject is
     * read once: it begins an instruction, or the sentence that says that what the sentence before destroyed can't be
     * regenerated.
     */
    @Rule({"608.2c", "701.19c"})
    static final Parser<Step> STEP_ABOUT = Parser.anyOf(
            opening("it").then(SAID_OF_OBJECTS).map(said -> said.apply(Scope::it)),
            opening("that")
                    .then(anyOf(
                            sequence(
                                            ABOUT_THAT,
                                            REST_OF_SENTENCE,
                                            (first, rest) -> new Sentence.Plain(rest.after(first)))
                                    .map(Step::saying),
                            sequence(
                                    References.THAT_ONE_BUT_SPELL,
                                    SAID_OF_OBJECTS,
                                    (object, rest) -> rest.apply(object)))),
            opening("the")
                    .then(anyOf(
                            sequence(
                                            ABOUT_THE,
                                            REST_OF_SENTENCE,
                                            (first, rest) -> new Sentence.Plain(rest.after(first)))
                                    .map(Step::saying),
                            phrase("creature").then(NO_REGENERATION))),
            phrase("They").then(NO_REGENERATION),
            phrase("A creature destroyed this way").then(NO_REGENERATION));

    /**
     * What "you may" is said of where a sentence begins, read once: a cost, an action, or any instruction. The sentence
     * after it tells which it is.
     */
    @Rule({"118.12", "608.2d"})
    static final Parser<Offer> OFFER = Parser.anyOf(
            PAID.map(Offer::toPay),
            ACT.map(Offer::of),
            HAVE.map(effects -> new Offer(Optional.empty(), Optional.of(effects), Optional.of(effects))),
            COPY_CARD.map(effects -> new Offer(Optional.empty(), Optional.of(effects), Optional.empty())),
            YOURS.map(told -> {
                var effects = one(told.action().apply(new Selection.You()));
                return new Offer(
                        Optional.empty(),
                        told.isUsual() ? Optional.of(effects) : Optional.empty(),
                        Optional.of(effects));
            }),
            opening("you")
                    .then(anyOf(phrase("may").then(LAND_PLAYS).map(Clauses::one), YOU))
                    .map(Offer::toDo),
            anyOf(COMMAND, IF_DIFFERENCE, CHOOSE, ABOUT).map(Offer::toDo));

    /**
     * A sentence that "you" begins. After "you may", what the player may do is read once: alone in its sentence, it can
     * be what "If you do," is about. "May" governs every action that follows it without a subject of its own.
     */
    @Rule({"608.2d", "603.5"})
    static final Parser<Sentence> SAID_OF_YOU = opening("you")
            .then(Parser.anyOf(
                    phrase("may")
                            .then(Parser.anyOf(
                                    sequence(OFFER, JOINT.then(SIMPLE).zeroOrMore(), ENDING, Clauses::offered)
                                            .suchThat(Optional::isPresent, "an instruction")
                                            .map(Optional::orElseThrow),
                                    sequence(
                                            LAND_PLAYS
                                                    .map(Clauses::one)
                                                    .optionallyFollowedBy(
                                                            MODIFIER, (effects, change) -> change.apply(effects)),
                                            ENDING,
                                            Clauses::plain))),
                    sequence(
                            anyOf(
                                    Processes.COIN_FLIPS,
                                    YOU.optionallyFollowedBy(MODIFIER, (effects, change) -> change.apply(effects))),
                            ENDING,
                            Clauses::plain)));

    /**
     * A sentence that a verb of a cost begins. Alone in its sentence, the act can be the cost that "If you can't," is
     * about.
     */
    @Rule({"118.3", "608.2c"})
    static final Parser<Sentence> SAID_BY_ACT = sequence(
                    ACT_OR_PAY, REST_OF_SENTENCE, (act, rest) -> acted(List.of(act), rest.change(), rest.others()))
            .suchThat(Optional::isPresent, "an instruction")
            .map(Optional::orElseThrow);

    /** A sentence that the object with the ability is the subject of. */
    static final Parser<Sentence> SAID_OF_THIS = sequence(
            References.THIS_OBJECT,
            OF_THIS,
            REST_OF_SENTENCE,
            (object, clause, rest) -> new Sentence.Plain(rest.after(clause.apply(object))));

    /** A sentence that a choice begins. */
    static final Parser<Sentence> SAID_BY_CHOICE =
            sequence(CHOOSE, REST_OF_SENTENCE, (first, rest) -> new Sentence.Plain(rest.after(first)));

    /** A sentence after "if", when it is not the condition of one: the cards that "you" draw if a player has more. */
    @Rule({"121.1", "608.2c"})
    static final Parser<Sentence> SAID_IF_DIFFERENCE =
            sequence(DIFFERENCE, REST_OF_SENTENCE, (first, rest) -> new Sentence.Plain(rest.after(first)));

    /** A sentence after "if you" that depends on coin flips: "if you win two or more flips, …". */
    @Rule({"608.2c", "705.2"})
    static final Parser<Sentence> SAID_IF_FLIPPED = sequence(
            Processes.FLIPS.followedBy(","),
            SENTENCE,
            (condition, effects) -> new Sentence.Plain(ifFlipped(condition, effects)));

    /** A sentence that "if" begins where an instruction follows a comma, as after the event of a triggered ability. */
    @Rule("608.2c")
    static final Parser<Sentence> SAID_BY_IF =
            phrase("if").then(anyOf(SAID_IF_DIFFERENCE, phrase("you").then(SAID_IF_FLIPPED)));

    /**
     * A sentence that begins with none of the words that other sentences can begin with: not with "If" or "if",
     * "choose", a verb of a cost, "it", "that", "the", or the object with the ability.
     */
    @Rule("608.2c")
    static final Parser<Sentence> SAID_OTHERWISE = Parser.anyOf(
            SAID_OF_YOU,
            sequence(phrase("Then").then(CLAUSE), ENDING, Clauses::plain),
            sequence(
                    anyOf(COMMAND, YOUR_COMMAND, ABOUT_OTHERS),
                    REST_OF_SENTENCE,
                    (first, rest) -> new Sentence.Plain(rest.after(first))));

    /** A sentence, or what "If" begins, when it begins with none of the words that something else can begin with. */
    static final Parser<Step> STEP_PLAIN = anyOf(IF, STEP_ABOUT, SAID_OTHERWISE.map(Step::saying));

    /**
     * A sentence, or what "If" begins, when it begins neither with "choose" nor with "if", which the condition of a
     * triggered ability also begins with.
     */
    static final Parser<Step> STEP_BUT_CHOOSE_OR_IF =
            anyOf(STEP_PLAIN, anyOf(SAID_BY_ACT, SAID_OF_THIS).map(Step::saying));

    /** A sentence, or what "If" begins, when it does not begin with "choose". */
    static final Parser<Step> STEP_BUT_CHOOSE = anyOf(STEP_BUT_CHOOSE_OR_IF, SAID_BY_IF.map(Step::saying));

    /**
     * A sentence, or what "If" begins, when it begins with none of the words that something else than an instruction
     * can begin with where the text of a spell begins: "choose", a verb of a cost, or the spell.
     */
    static final Parser<Step> STEP_OTHERWISE = anyOf(STEP_PLAIN, SAID_BY_IF.map(Step::saying));

    /** One more sentence of a spell or ability, or what "If" begins. */
    @Rule("608.2c")
    static final Parser<Step> NEXT = anyOf(STEP_BUT_CHOOSE, SAID_BY_CHOICE.map(Step::saying));

    /** The sentences after the first one of a spell or ability. */
    @Rule("608.2c")
    static final Parser<List<Step>>.OrEmpty MORE = NEXT.zeroOrMore();

    /** Everything that a spell or ability does. */
    @Rule("608.2c")
    static final Parser<Phrase<List<Effect>>> EFFECTS = NEXT.atLeastOnce().map(Clauses::together);

    /** Everything that a spell or ability does, when it does not begin with "choose". */
    static final Parser<Phrase<List<Effect>>> EFFECTS_BUT_CHOOSE =
            sequence(STEP_BUT_CHOOSE, MORE, (first, more) -> together(prepend(first, more)));

    /**
     * Everything that a triggered ability does, when it begins neither with "choose" nor with "if", which its condition
     * also begins with.
     */
    static final Parser<Phrase<List<Effect>>> EFFECTS_BUT_CHOOSE_OR_IF =
            sequence(STEP_BUT_CHOOSE_OR_IF, MORE, (first, more) -> together(prepend(first, more)));

    /** Everything that a triggered ability does, after "if", when that word does not begin its condition. */
    static final Parser<Phrase<List<Effect>>> AFTER_IF =
            sequence(SAID_IF_DIFFERENCE, MORE, (first, more) -> together(prepend(Step.saying(first), more)));

    /** Everything that a triggered ability does, after "if you", when these words do not begin its condition. */
    static final Parser<Phrase<List<Effect>>> AFTER_IF_YOU =
            sequence(SAID_IF_FLIPPED, MORE, (first, more) -> together(prepend(Step.saying(first), more)));

    /**
     * Everything that a spell does, when its text begins with none of the words that something else than an instruction
     * can begin with: "choose", a verb of a cost, or the spell.
     */
    static final Parser<Phrase<List<Effect>>> EFFECTS_OTHERWISE =
            sequence(STEP_OTHERWISE, MORE, (first, more) -> together(prepend(first, more)));

    /**
     * Everything that a spell or ability does after its first instruction, which is read before it: "choose" can begin
     * the modes as well.
     */
    static final Parser<UnaryOperator<Phrase<List<Effect>>>> AFTER_FIRST = sequence(
            REST_OF_SENTENCE,
            MORE,
            (rest, more) -> first -> together(prepend(Step.saying(new Sentence.Plain(rest.after(first))), more)));

    /**
     * Everything that a spell does after the object with the ability, which is read before it: "This spell can't be
     * countered" is not an instruction. Only a creature can block, so a spell is not said to be unable to.
     */
    @Rule({"506.4", "608.2c"})
    static final Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> AFTER_THIS = sequence(
            OF_THIS_SPELL,
            REST_OF_SENTENCE,
            MORE,
            (clause, rest, more) -> object ->
                    together(prepend(Step.saying(new Sentence.Plain(rest.after(clause.apply(object)))), more)));

    /**
     * Everything that a spell does after the acts that it begins with, which are read before it, when a comma does not
     * follow them: "Sacrifice a creature" begins an instruction, and also the cost of an activated ability.
     */
    @Rule({"118.3", "608.2c"})
    static final Parser<Function<List<Act>, Optional<Phrase<List<Effect>>>>> AFTER_ACTS = Parser.anyOf(
            sequence(
                    MODIFIER,
                    ENDING,
                    MORE,
                    (change, others, more) -> acts -> acted(acts, Optional.of(change), others)
                            .map(sentence -> together(prepend(Step.saying(sentence), more)))),
            sequence(
                    phrase("and").then(CLAUSE),
                    ENDING,
                    MORE,
                    (next, others, more) -> acts -> acted(acts, Optional.empty(), prepend(next, others))
                            .map(sentence -> together(prepend(Step.saying(sentence), more)))),
            string(".")
                    .then(MORE)
                    .map(more -> acts -> acted(acts, Optional.empty(), List.of())
                            .map(sentence -> together(prepend(Step.saying(sentence), more)))));

    /**
     * Everything that a spell does after the acts that it begins with and a comma, when an instruction follows that is
     * not one more act: "Sacrifice a creature, then draw a card."
     */
    @Rule({"118.3", "608.2c"})
    static final Parser<Function<List<Act>, Optional<Phrase<List<Effect>>>>> AFTER_ACTS_AND_COMMA = sequence(
            anyOf(phrase("then", "and").then(CLAUSE), CLAUSE_BUT_ACT),
            ENDING,
            MORE,
            (next, others, more) -> acts -> acted(acts, Optional.empty(), prepend(next, others))
                    .map(sentence -> together(prepend(Step.saying(sentence), more))));

    private Clauses() {}

    /** Returns a meaning that no text has: the words follow the grammar, but not the words before them. */
    private static <T> Phrase<T> unclear(String message) {
        return _ -> {
            throw new UnclearTextException(message);
        };
    }

    /** Returns the sentences of a spell or ability in order, each with the meaning that the ones after it give it. */
    @Rule("608.2c")
    private static Phrase<List<Effect>> together(List<Step> steps) {
        var sentences = new ArrayList<Sentence>();
        steps.forEach(step -> step.after(sentences));
        return concat(sentences.stream().map(Sentence::effects).toList());
    }

    private static Sentence plain(Phrase<List<Effect>> first, List<Phrase<List<Effect>>> others) {
        return new Sentence.Plain(inOrder(first, others));
    }

    private static Phrase<List<Effect>> mayDo(Phrase<List<Effect>> effects) {
        return effects.map(all -> List.of(new Effect.May(new Selection.You(), all)));
    }

    /**
     * Returns the sentence that "you may" begins. Alone in it, what the player may do can still be a cost; with more
     * instructions, it is an instruction, and "may" governs those that have no subject of their own.
     *
     * @param also the instructions that "may" governs as well
     * @param others the instructions after them
     */
    @Rule("608.2d")
    private static Optional<Sentence> offered(
            Offer offer, List<Phrase<List<Effect>>> also, List<Phrase<List<Effect>>> others) {
        if (also.isEmpty() && others.isEmpty()) {
            return Optional.of(new Sentence.Offered(offer));
        }
        return offer.may().map(first -> plain(mayDo(concat(prepend(first, also))), others));
    }

    /**
     * Returns the sentence that acts begin. One act alone can still be a cost; with anything else, each act is an
     * instruction, or the words are no sentence.
     *
     * @param change what changes the last act, if the words say so
     * @param others the instructions after the acts
     */
    @Rule({"118.3", "608.2c"})
    private static Optional<Sentence> acted(
            List<Act> acts, Optional<UnaryOperator<Phrase<List<Effect>>>> change, List<Phrase<List<Effect>>> others) {
        if (acts.size() == 1 && change.isEmpty() && others.isEmpty()) {
            return Optional.of(new Sentence.Acted(acts.getFirst()));
        }
        if (acts.stream().anyMatch(act -> act.effects().isEmpty())) {
            return Optional.empty();
        }
        var clauses = new ArrayList<Phrase<List<Effect>>>();
        acts.forEach(act -> clauses.add(act.effects().orElseThrow()));
        change.ifPresent(changed -> clauses.add(changed.apply(clauses.removeLast())));
        clauses.addAll(others);
        return Optional.of(plain(clauses.getFirst(), List.copyOf(clauses.subList(1, clauses.size()))));
    }

    /**
     * What happens if the player does what the sentence before offered. A cost is then what the player may pay. An
     * action is one choice with what follows it: the second part happens only with the first, and only if a condition
     * that "and" adds is true as well.
     */
    @Rule({"118.12", "608.2d"})
    private static Step ifYouDo(Optional<Phrase<Condition>> condition, Phrase<List<Effect>> then) {
        return Step.changing(last -> {
            if (!(last instanceof Sentence.Offered(var offer))) {
                throw new UnclearTextException("No sentence before \"If you do\" says what a player may do");
            }
            if (offer.cost().isPresent() && condition.isEmpty()) {
                var cost = offer.cost().get();
                return scope -> {
                    var price = cost.in(scope);
                    return List.of(
                            new Effect.If(new Condition.Pays(new Selection.You(), price), then.in(scope), List.of()));
                };
            }
            var done = offer.done()
                    .orElseThrow(() -> new UnclearTextException("\"If you do\" follows no action of a player"));
            return scope -> {
                var all = new ArrayList<>(done.in(scope));
                var also = condition.map(guessed -> guessed.in(scope));
                var rest = then.in(scope);
                all.addAll(also.map(guessed -> List.<Effect>of(new Effect.If(guessed, rest, List.of())))
                        .orElse(rest));
                return List.of(new Effect.May(new Selection.You(), all));
            };
        });
    }

    /**
     * What happens if the player can't do what the sentence before told: the action is a cost, which the player pays if
     * able.
     */
    @Rule({"118.3", "118.12"})
    private static Step ifYouCant(Phrase<List<Effect>> effects) {
        return Step.changing(last -> {
            if (!(last instanceof Sentence.Acted(var act)) || act.cost().isEmpty()) {
                throw new UnclearTextException("No sentence before \"If you can't\" tells a player to pay a cost");
            }
            var cost = act.cost().get();
            return scope -> {
                var paid = new Condition.MustPay(new Selection.You(), new Cost(List.of(cost.in(scope))));
                return List.of(new Effect.If(new Condition.Unless(paid), effects.in(scope), List.of()));
            };
        });
    }

    /**
     * A sentence after one that ends with "if you had no cards in hand at the beginning of this turn": "had" is about
     * the same moment, the only one that the sentence before named.
     */
    @Rule({"500.1", "608.2c", "608.2i"})
    private static Step ifHadACard(Phrase<List<Effect>> then) {
        return Step.altering(effects -> scope -> {
            var first = effects.in(scope);
            if (first.size() != 1
                    || !(first.getFirst() instanceof Effect.If(var condition, var _, var other))
                    || !condition.equals(Conditions.HAD_NO_CARDS)
                    || !other.isEmpty()) {
                throw new UnclearTextException("It is not clear when the player had a card in hand");
            }
            return List.of(first.getFirst(), new Effect.If(Conditions.HAD_A_CARD, then.in(scope), List.of()));
        });
    }

    /** What happens after coin flips: "If you win two or more flips, …". */
    @Rule({"608.2c", "705.2"})
    private static Phrase<List<Effect>> ifFlipped(Condition condition, Phrase<List<Effect>> effects) {
        return effects.map(then -> List.of(new Effect.If(condition, then, List.of())));
    }

    /** Returns instructions that are followed only if something is true by then, which is found out first. */
    @Rule("608.2c")
    private static Phrase<List<Effect>> ifTrue(Phrase<Condition> condition, Phrase<List<Effect>> effects) {
        return scope -> {
            var outcome = condition.in(scope);
            return List.of(new Effect.If(outcome, effects.in(scope), List.of()));
        };
    }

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

    private static Phrase<Effect> moved(
            Phrase<Selection.OfObjects> objects, Function<Selection.OfObjects, Destination> destination) {
        return objects.map(moved -> move(moved, destination));
    }

    /**
     * The abilities that follow the first one of a list, and the words that say that they last for this turn.
     *
     * @param ability one item of the list, which can stand for several abilities
     */
    private static Parser<Function<List<KeywordAbility>, List<Modification>>> moreAbilitiesThisTurn(
            Parser<List<KeywordAbility>> ability) {
        return sequence(
                Lists.andListTail(ability).orElse(List.of()),
                Words.UNTIL_END_OF_TURN.then(X_OF_THIS.optional()),
                (more, x) -> first -> defined(
                        Stream.concat(first.stream(), Keywords.flatten(more).stream())
                                .<Modification>map(Modification.GainAbility::new)
                                .toList(),
                        x));
    }

    private static Phrase<List<Effect>> countering(Phrase<Selection.OfObjects> objects) {
        return objects.map(spell -> List.of(new Effect.Counter(spell)));
    }

    /**
     * Everything that objects do, or that happens to them, after their description. What a permanent becomes without a
     * duration, it is until the end of the game.
     *
     * @param has what the objects have, after "has"
     * @param canBlock whether the objects can be creatures, which can be unable to block
     */
    @Rule("611.2a")
    private static Parser<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>> ofObjects(
            Parser<Function<Selection.OfObjects, Effect>> has, boolean canBlock) {
        var size = Stream.of(
                GETS_THIS_TURN.map(Clauses::thisTurn),
                phrase("gain", "have").then(ABILITIES_THIS_TURN).map(Clauses::thisTurn),
                phrase("has").then(has),
                IS_LAND_TYPE);
        return Parser.anyOf(
                phrase("gains")
                        .then(Parser.<Function<Phrase<Selection.OfObjects>, Phrase<List<Effect>>>>anyOf(
                                ABILITIES_OF,
                                opening("protection")
                                        .then(PROTECTION_THIS_TURN)
                                        .map(effects -> objects -> objects.map(effects)),
                                OTHER_ABILITIES_THIS_TURN.map(effects -> objects -> objects.map(effects)))),
                DAMAGE,
                (canBlock ? Stream.concat(size, Stream.of(CANT_BLOCK)) : size)
                        .collect(Parser.or())
                        .map(effect -> objects -> objects.map(effect).map(List::of)),
                phrase("becomes")
                        .then(Parser.<Function<Selection.OfObjects, List<Effect>>>anyOf(
                                CHOSEN_COLOR,
                                STILL_CREATURE.map(changes -> changed -> List.of(new Effect.Apply(
                                        new Continuous.Modify(changed, changes), Duration.Fixed.INDEFINITE)))))
                        .map(effects -> objects -> objects.map(effects)));
    }

    private static Phrase<List<Effect>> one(Phrase<Effect> effect) {
        return effect.map(List::of);
    }

    private static Function<Selection.OfPlayers, Phrase<List<Effect>>> single(
            Function<Selection.OfPlayers, Phrase<Effect>> action) {
        return players -> one(action.apply(players));
    }

    /** Applies what a sentence says to what it is said of. */
    private static <S> Phrase<List<Effect>> said(Phrase<S> subject, Function<Phrase<S>, Phrase<List<Effect>>> clause) {
        return clause.apply(subject);
    }

    private static Phrase<Effect> exiled(Phrase<Selection.OfObjects> objects, Optional<ObjectFilter> attached) {
        return objects.map(moved -> new Effect.Exile(
                attached.map(filter -> withAttached(moved, filter)).orElse(moved)));
    }

    /**
     * What another player does, by the verb in the third person. Each verb is read once.
     *
     * @param putsThat what the player puts, after "puts that"
     */
    private static Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> theirAction(
            Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> putsThat) {
        return Parser.anyOf(
                playerAction(
                                verb -> phrase(verb + "s"),
                                Map.of("discard", DISCARDS, "reveal", REVEALS, "gain", GAINS_CONTROL))
                        .map(Clauses::single),
                phrase("puts")
                        .then(Parser.<Function<Selection.OfPlayers, Phrase<List<Effect>>>>anyOf(
                                phrase("a").then(PUTS_A),
                                phrase("that").then(putsThat),
                                sequence(
                                        Amounts.NUMBER,
                                        COUNTERS_OF_KIND,
                                        (amount, counters) -> _ -> one(counters.apply(amount))),
                                CardClauses.REPLACE_HAND.map(replace -> players -> Phrase.of(replace.apply(players))))),
                phrase("exiles")
                        .then(Parser.<Function<Selection.OfPlayers, Phrase<List<Effect>>>>anyOf(
                                phrase("a")
                                        .then(Nouns.CARD)
                                        .followedBy(phrase("from their graveyard"))
                                        .map(cards -> players -> Phrase.of(List.of(new Effect.Exile(
                                                new Selection.Chosen(
                                                        players,
                                                        Amount.of(1),
                                                        new Objects(new PlayerZone.Graveyard(players), cards)),
                                                List.of(new Exiling.By(players)))))),
                                Processes.CONTEST)),
                CardClauses.GUESSES.map(Clauses::single),
                phrase("chooses")
                        .then(Parser.<Function<Selection.OfPlayers, Phrase<List<Effect>>>>anyOf(
                                CHOOSES_TARGET,
                                CardClauses.NAMES_AND_REVEALS,
                                Lists.orList(STEP_OR_PHASE)
                                        .map(options -> players ->
                                                Phrase.of(List.of(new Effect.ChooseStepOrPhase(players, options)))))),
                phrase("skips")
                        .then(Parser.<Skipped>anyOf(
                                phrase("their next").then(STEP_OR_PHASE).map(Skipped.Next::new),
                                phrase("each instance of the chosen step or phase")
                                        .followedBy(Words.THIS_TURN)
                                        .thenReturn(
                                                new Skipped.EachThisTurn(new TurnPeriodChoice.ChosenStepOrPhase()))))
                        .map(skipped -> players -> Phrase.of(List.of(new Effect.Skip(players, skipped)))));
    }

    /** Everything that other players do, may do, or get, after their description. */
    private static Parser<Function<Phrase<Selection.OfPlayers>, Phrase<List<Effect>>>> thirdPerson(
            Parser<Function<Selection.OfPlayers, Phrase<List<Effect>>>> action) {
        return Parser.anyOf(
                phrase("may")
                        .then(anyOf(
                                CardClauses.MAY_PUT_FROM_HAND.map(put -> players -> players.map(put)),
                                YOUR_ACTION.map(chosen -> players -> may(players, chosen)))),
                phrase("adds")
                        .then(ManaClauses.ADDED)
                        .map(add ->
                                players -> scope -> add.apply(players.in(scope)).in(scope)),
                actions(action).map(actions -> players -> sameSubject(players, actions)));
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

    /** What players do, with the form of the verb that their person takes. Each verb is read once. */
    private static Parser<Function<Selection.OfPlayers, Phrase<Effect>>> playerAction(
            Function<String, Parser<String>> verb,
            Map<String, Parser<Function<Selection.OfPlayers, Phrase<Effect>>>> more) {
        return told(verb, more, Set.of()).map(Told::action);
    }

    /**
     * What players do, with the form of the verb that their person takes. Each verb is read once: what only some
     * players can be told follows the same verb, after what every player can be told.
     *
     * @param verb the form of a verb
     * @param more what only these players can be told, by verb
     * @param omitted the verbs that these players are not told here
     */
    private static Parser<Told> told(
            Function<String, Parser<String>> verb,
            Map<String, Parser<Function<Selection.OfPlayers, Phrase<Effect>>>> more,
            Set<String> omitted) {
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
                .filter(action -> !omitted.contains(action.getKey()))
                .map(action -> {
                    var everyone = action.getValue().map(told -> new Told(told, true));
                    return verb.apply(action.getKey())
                            .then(
                                    more.containsKey(action.getKey())
                                            ? Parser.anyOf(
                                                    everyone,
                                                    more.get(action.getKey()).map(told -> new Told(told, false)))
                                            : everyone);
                });
        return Stream.concat(
                        actions, Stream.of(verb.apply("shuffle").then(SHUFFLED).map(told -> new Told(told, true))))
                .collect(Parser.or());
    }

    /** What is discarded after the word "card" or "cards": cards of a kind as a cost, or a number of cards. */
    private static Parser<Function<Amount, Act>> cardsToDiscard(String word) {
        return Parser.anyOf(
                Nouns.DESCRIBED_CARD.map(cards -> amount -> Act.cost(discard(amount, cards))),
                sequence(
                        Nouns.CARD_WORD,
                        Parser.<BiFunction<Amount, Boolean, Act>>anyOf(
                                        Nouns.CARD_QUALITY.map(
                                                quality -> (amount, agrees) -> Act.cost(discard(amount, quality))),
                                        Amounts.FOR_EACH.map(count -> (amount, agrees) ->
                                                agrees ? discarded(Amounts.times(amount, count)) : Act.NEITHER))
                                .orElse((amount, agrees) -> new Act(
                                        Optional.of(Phrase.of(discard(amount, new ObjectFilter.Any()))),
                                        agrees ? discarded(amount).effects() : Optional.empty(),
                                        true)),
                        (read, rest) -> amount -> rest.apply(amount, read.equals(word))));
    }

    /** Returns the cost of discarding cards of a kind that "you" choose. */
    @Rule("701.9a")
    private static CostComponent discard(Amount amount, ObjectFilter cards) {
        return new CostComponent.Discard(Costs.chosen(amount, cards, YOUR_HAND));
    }

    /** Returns the act of discarding a number of cards, which is only an effect. */
    @Rule("701.9a")
    private static Act discarded(Amount amount) {
        return new Act(
                Optional.empty(),
                Optional.of(Phrase.of(
                        List.of(new Effect.Discard(new Selection.You(), new Discarded.CardsOfChoice(amount))))),
                true);
    }

    @Rule("701.21a")
    private static Effect sacrificed(Selection.OfObjects objects) {
        return new Effect.Sacrifice(new Selection.You(), objects);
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
            Phrase<Selection.OfPlayers> subject, List<Function<Selection.OfPlayers, Phrase<List<Effect>>>> actions) {
        if (actions.stream().allMatch(ByRevealer.class::isInstance)) {
            return concat(actions.stream()
                    .map(action -> ((ByRevealer) action).effects())
                    .toList());
        }
        return scope -> {
            var players = subject.in(scope);
            return Clauses.<Effect>concat(actions.stream()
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

    /** A clause about a subject, with what changes it: "unless" and "if" are about the clause that they follow. */
    private static <S> Parser<Function<Phrase<S>, Phrase<List<Effect>>>> changed(
            Parser<Function<Phrase<S>, Phrase<List<Effect>>>> clause) {
        return clause.optionallyFollowedBy(MODIFIER, (said, change) -> subject -> change.apply(said.apply(subject)));
    }

    /**
     * A group after damage and "and", whose words are read once: the subject of another clause if that clause follows,
     * and one more group that is dealt the damage if it does not.
     */
    @Rule({"120.1", "608.2c"})
    private static <S extends Selection> Parser<Also> also(
            Parser<Phrase<S>> group, Parser<Function<Phrase<S>, Phrase<List<Effect>>>> does) {
        return sequence(
                group,
                does.optional(),
                (subject, said) -> said.map(clause -> Also.clause(clause.apply(subject)))
                        .orElseGet(() -> Also.damage(first -> alsoTo(first, References.widen(subject)))));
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

    /**
     * What the player who revealed cards from a library does with them. "The player" is then the owner of that library,
     * whom the effects name themselves, so these words are not looked up among the players that were mentioned.
     *
     * @param effects what that player does
     */
    @Rule("701.20b")
    record ByRevealer(Phrase<List<Effect>> effects) implements Function<Selection.OfPlayers, Phrase<List<Effect>>> {
        @Override
        public Phrase<List<Effect>> apply(Selection.OfPlayers player) {
            return effects;
        }
    }

    /**
     * A verb and its object, read once where a cost and an instruction can both begin. "Sacrifice a creature" is a cost
     * before ":" and before ". If you can't,", and an effect before a period. The words after it tell which it is; a
     * form that only one of them has cannot be the other.
     *
     * @param cost what a player pays, if the words can be a cost
     * @param effects what happens, if the words can be an instruction
     * @param isAction whether the instruction is a plain action of a player, which "If you do" can follow
     */
    @Rule({"118.3", "608.2c"})
    record Act(Optional<Phrase<CostComponent>> cost, Optional<Phrase<List<Effect>>> effects, boolean isAction) {
        /** Words that are neither: the parser that reads them fails. */
        static final Act NEITHER = new Act(Optional.empty(), Optional.empty(), false);

        static Act cost(CostComponent cost) {
            return new Act(Optional.of(Phrase.of(cost)), Optional.empty(), false);
        }

        static Act effect(Phrase<? extends Effect> effect) {
            return effects(effect.map(List::of));
        }

        static Act effects(Phrase<List<Effect>> effects) {
            return new Act(Optional.empty(), Optional.of(effects), false);
        }
    }

    /**
     * Objects after a verb that can begin a cost and an instruction.
     *
     * @param paid the objects, if a player can pay a cost with them
     * @param affected the objects, if an effect can act on them
     */
    record Touched(Optional<Phrase<Selection.OfObjects>> paid, Optional<Phrase<Selection.OfObjects>> affected) {
        static Touched paid(Selection.OfObjects objects) {
            return new Touched(Optional.of(Phrase.of(objects)), Optional.empty());
        }

        static Touched affected(Phrase<Selection.OfObjects> objects) {
            return new Touched(Optional.empty(), Optional.of(objects));
        }
    }

    /**
     * What a player is told to do.
     *
     * @param action the action, for the players who are told
     * @param isUsual whether every player can be told it, as "draw a card", and not only the controller
     */
    record Told(Function<Selection.OfPlayers, Phrase<Effect>> action, boolean isUsual) {}

    /**
     * What "you may" is said of, read once. The words after the sentence tell what it is: the cost that "If you do," is
     * about, the action that it is about, or what the player may do and nothing more.
     *
     * @param cost what the player may pay, if the words can be a cost
     * @param done what the player may do, if the words are an action that "If you do," can follow
     * @param may what the player may do, if the words can be an instruction
     */
    @Rule({"118.12", "608.2d"})
    record Offer(Optional<Phrase<Cost>> cost, Optional<Phrase<List<Effect>>> done, Optional<Phrase<List<Effect>>> may) {
        static Offer of(Act act) {
            return new Offer(
                    act.cost().map(part -> part.map(paid -> new Cost(List.of(paid)))),
                    act.isAction() ? act.effects() : Optional.empty(),
                    act.effects());
        }

        static Offer toPay(Phrase<Cost> cost) {
            return new Offer(Optional.of(cost), Optional.empty(), Optional.empty());
        }

        static Offer toDo(Phrase<List<Effect>> effects) {
            return new Offer(Optional.empty(), Optional.empty(), Optional.of(effects));
        }
    }

    /**
     * What follows a portion of damage after "and".
     *
     * @param damage what it makes of the damage before it: more portions, or more recipients
     * @param clause the clause that it begins, if its group is not dealt the damage
     */
    @Rule({"120.1", "608.2c"})
    record Also(UnaryOperator<Phrase<List<Damage.To>>> damage, Phrase<List<Effect>> clause) {
        static final Also NOTHING = damage(first -> first);

        static Also damage(UnaryOperator<Phrase<List<Damage.To>>> damage) {
            return new Also(damage, Phrase.of(List.of()));
        }

        static Also clause(Phrase<List<Effect>> clause) {
            return new Also(first -> first, clause);
        }
    }

    /**
     * The rest of a sentence after its first instruction.
     *
     * @param change what changes the first instruction, if the words say so
     * @param others the instructions that follow it
     */
    record Rest(Optional<UnaryOperator<Phrase<List<Effect>>>> change, List<Phrase<List<Effect>>> others) {
        Phrase<List<Effect>> after(Phrase<List<Effect>> first) {
            return inOrder(change.map(changed -> changed.apply(first)).orElse(first), others);
        }
    }

    /**
     * A sentence as it was read, before the next one tells what it means. "Sacrifice a creature." is an effect, but the
     * payment of a cost if "If you can't," follows; "You may pay {2}." offers a cost that "If you do," is about.
     */
    @Rule({"118.12", "608.2c"})
    sealed interface Sentence {
        /** Returns what the sentence does when the one after it does not give it another meaning. */
        Phrase<List<Effect>> effects();

        /** A sentence with one meaning. */
        record Plain(Phrase<List<Effect>> effects) implements Sentence {}

        /** An act alone, as in "Sacrifice a creature." */
        record Acted(Act act) implements Sentence {
            @Override
            public Phrase<List<Effect>> effects() {
                return act.effects().orElseGet(() -> unclear("A cost is paid, and nothing says what for"));
            }
        }

        /** "You may" and what the player may pay or do, as in "You may pay {2}." */
        record Offered(Offer offer) implements Sentence {
            @Override
            public Phrase<List<Effect>> effects() {
                return offer.may()
                        .map(Clauses::mayDo)
                        .orElseGet(() -> unclear("A player may pay or do something, and nothing says what for"));
            }
        }
    }

    /** What a sentence does to the sentences before it: it follows them, or it changes the last one. */
    @Rule("608.2c")
    @FunctionalInterface
    interface Step {
        void after(List<Sentence> sentences);

        /** A sentence that follows the others. */
        static Step saying(Sentence sentence) {
            return sentences -> sentences.add(sentence);
        }

        /** A sentence about the one before it, which it gives another meaning. */
        static Step changing(Function<Sentence, Phrase<List<Effect>>> change) {
            return sentences -> sentences.add(new Sentence.Plain(
                    sentences.isEmpty()
                            ? unclear("A sentence about the one before it comes first")
                            : change.apply(sentences.removeLast())));
        }

        /** A sentence about the one before it, which changes what that one does. */
        static Step altering(UnaryOperator<Phrase<List<Effect>>> change) {
            return changing(last -> change.apply(last.effects()));
        }
    }
}
