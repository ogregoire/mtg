package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.effect.CounterKind;
import be.imgn.mtg.oracle.effect.Removed;
import be.imgn.mtg.oracle.select.Location;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.PlayerZone;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Rounding;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** The costs of activated abilities, and those that an effect asks for. */
@Rule("602.1a")
final class Costs {
    static final Parser<Quantity> QUANTITY =
            Parser.<Quantity>anyOf(Words.ARTICLE.thenReturn(Amount.of(1)), Amounts.NUMBER);

    static final Parser<CostComponent> SYMBOLS = Parser.<CostComponent>anyOf(
            Symbols.TAP.thenReturn(new CostComponent.Tap(new Selection.This())),
            Symbols.MANA_COST.map(CostComponent.Mana::new));

    /** What is sacrificed: the object with the ability, or permanents that the player chooses. */
    @Rule("701.21a")
    static final Parser<Phrase<CostComponent>> SACRIFICE = opening("sacrifice")
            .then(anyOf(
                    References.THIS_OBJECT,
                    chosen(Nouns.PERMANENT, Zone.BATTLEFIELD).map(Phrase::of)))
            .map(objects -> objects.map(CostComponent.Sacrifice::new));

    /** What is discarded: this card, or cards that the player chooses. */
    @Rule("701.9a")
    static final Parser<CostComponent> DISCARD = opening("discard")
            .then(anyOf(
                    phrase("this card").<Selection.OfObjects>thenReturn(new Selection.This()),
                    chosen(Nouns.CARD, new PlayerZone.Hand(new Selection.You()))))
            .map(CostComponent.Discard::new);

    /** Life that is paid, after "pay": a number, or half of the life total. */
    @Rule("119.4")
    static final Parser<CostComponent> LIFE = Parser.<Amount>anyOf(
                    phrase("half your life, rounded up")
                            .thenReturn(new Amount.Half(new Amount.LifeTotal(new Selection.You()), Rounding.UP)),
                    Amounts.NUMBER.followedBy(phrase("life")))
            .map(CostComponent.PayLife::new);

    static final Parser<CostComponent> OTHER_ACTIONS = Parser.<CostComponent>anyOf(
            opening("tap").then(chosen(Nouns.PERMANENT, Zone.BATTLEFIELD)).map(CostComponent.Tap::new),
            DISCARD,
            opening("exile the top")
                    .then(Amounts.NUMBER)
                    .followedBy(phrase("cards of your library"))
                    .map(amount -> new CostComponent.Exile(
                            new Selection.Top(amount, new PlayerZone.Library(new Selection.You())))));

    /** Counters to remove, of a kind or, as in "remove a counter from a permanent you control", of any kind. */
    @Rule({"118.3", "122.1"})
    static final Parser<Phrase<CostComponent>> REMOVE_COUNTERS = sequence(
            opening("remove")
                    .then(Parser.<Removed>anyOf(
                            Words.ALL_WITHIN.thenReturn(new Removed.All()),
                            phrase("a").thenReturn(Amount.of(1)),
                            Amounts.NUMBER)),
            Counters.KIND
                    .orElse(new CounterKind.AnyKind())
                    .followedBy(Counters.WORD)
                    .followedBy(phrase("from")),
            anyOf(
                    References.THIS_OBJECT,
                    chosen(Nouns.PERMANENT, Zone.BATTLEFIELD).map(Phrase::of)),
            (amount, kind, objects) -> objects.map(from -> new CostComponent.RemoveCounters(from, amount, kind)));

    /** What a player does to pay without the verb "pay". */
    static final Parser<Phrase<CostComponent>> NOT_PAYING =
            anyOf(SACRIFICE, REMOVE_COUNTERS, OTHER_ACTIONS.map(Phrase::of));

    /** What a player does to pay, described with a verb. */
    static final Parser<Phrase<CostComponent>> ACTION =
            anyOf(NOT_PAYING, opening("pay").then(LIFE).map(Phrase::of));

    static final Parser<Phrase<CostComponent>> COMPONENT = anyOf(ACTION, SYMBOLS.map(Phrase::of));

    static final Parser<Phrase<Cost>> COST =
            COMPONENT.atLeastOnceDelimitedBy(",").map(parts -> Phrase.all(parts).map(Cost::new));

    /** Mana, once or for each of something: "{3}" and "{1} for each artifact you control". */
    @Rule({"118.1", "608.2h"})
    static final Parser<Cost> MANA = Symbols.MANA_COST
            .<CostComponent>map(CostComponent.Mana::new)
            .optionallyFollowedBy(Amounts.FOR_EACH, (mana, count) -> new CostComponent.ForEach(count, mana))
            .map(component -> new Cost(List.of(component)));

    /** Mana for each counter of a kind on the object that the sentence is about, which the caller knows. */
    @Rule({"118.1", "122.1"})
    static final Parser<Function<Selection.OfObjects, Cost>> MANA_FOR_ITS_COUNTERS = sequence(
            Symbols.MANA_COST.followedBy(phrase("for each")),
            Counters.KIND.followedBy(Counters.WORD).followedBy(phrase("on it")),
            (mana, kind) -> it -> new Cost(
                    List.of(new CostComponent.ForEach(new Amount.CountersOn(it, kind), new CostComponent.Mana(mana)))));

    /** The cost of a keyword: mana, or after a dash anything else, which then ends with a period. */
    @Rule("702.1")
    static final Parser<Cost> OF_KEYWORD =
            anyOf(MANA, string("—").then(COST).followedBy(".").map(cost -> cost.in(new Scope())));

    private Costs() {}

    /** Returns the objects of a kind that "you" choose to pay a cost with. */
    static Selection.OfObjects chosen(Quantity quantity, ObjectFilter filter, Location zone) {
        return new Selection.Chosen(new Selection.You(), quantity, new Objects(zone, filter));
    }

    private static Parser<Selection.OfObjects> chosen(Parser<ObjectFilter> description, Location zone) {
        return Parser.anyOf(
                sequence(QUANTITY, description, (quantity, filter) -> chosen(quantity, filter, zone)),
                phrase("another").then(description).map(filter -> another(filter, zone)));
    }

    /** Returns one object of a kind that "you" choose to pay a cost with, other than the object with the ability. */
    static Selection.OfObjects another(ObjectFilter filter, Location zone) {
        return chosen(Amount.of(1), Nouns.allOf(List.of(new ObjectFilter.Other(new Selection.This()), filter)), zone);
    }
}
