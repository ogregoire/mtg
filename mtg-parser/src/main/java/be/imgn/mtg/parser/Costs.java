package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Cost;
import be.imgn.mtg.oracle.ability.CostComponent;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;
import be.imgn.mtg.oracle.value.Rounding;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** The costs of activated abilities, and those that an effect asks for. */
@Rule("602.1a")
final class Costs {
    static final Parser<Quantity> QUANTITY =
            Parser.anyOf(phrase("a", "an").thenReturn(Quantity.exactly(1)), Amounts.NUMBER.map(Quantity.Exactly::new));

    static final Parser<Phrase<CostComponent>> SACRIFICE_THIS = opening("sacrifice")
            .then(References.THIS_OBJECT)
            .map(object -> object.map(_ -> new CostComponent.Sacrifice(Quantity.exactly(1), ObjectFilter.self())));

    static final Parser<CostComponent> SYMBOLS = Parser.<CostComponent>anyOf(
            Symbols.TAP.thenReturn(new CostComponent.Tap(new Selection.This())),
            Symbols.MANA_COST.map(CostComponent.Mana::new));

    static final Parser<CostComponent> OTHER_ACTIONS = Parser.<CostComponent>anyOf(
            opening("sacrifice").then(sequence(QUANTITY, Nouns.PERMANENT, CostComponent.Sacrifice::new)),
            opening("tap")
                    .then(sequence(
                            QUANTITY,
                            Nouns.PERMANENT,
                            (quantity, permanents) -> new CostComponent.Tap(new Selection.Chosen(
                                    new Selection.You(), quantity, new Objects(Zone.BATTLEFIELD, permanents))))),
            opening("discard this card")
                    .thenReturn(new CostComponent.Discard(Quantity.exactly(1), ObjectFilter.self())),
            opening("discard").then(sequence(QUANTITY, Nouns.CARD, CostComponent.Discard::new)),
            opening("pay")
                    .then(phrase("half your life, rounded up"))
                    .thenReturn(new CostComponent.PayLife(
                            new Amount.Half(new Amount.LifeTotal(new Selection.You()), Rounding.UP))),
            opening("pay").then(Amounts.NUMBER).followedBy(phrase("life")).map(CostComponent.PayLife::new));

    /** What a player does to pay, described with a verb. */
    static final Parser<Phrase<CostComponent>> ACTION = anyOf(SACRIFICE_THIS, OTHER_ACTIONS.map(Phrase::of));

    static final Parser<Phrase<CostComponent>> COMPONENT = anyOf(ACTION, SYMBOLS.map(Phrase::of));

    static final Parser<Phrase<Cost>> COST =
            COMPONENT.atLeastOnceDelimitedBy(",").map(parts -> Phrase.all(parts).map(Cost::new));

    static final Parser<Cost> MANA = Symbols.MANA_COST.map(cost -> new Cost(List.of(new CostComponent.Mana(cost))));

    private Costs() {}
}
