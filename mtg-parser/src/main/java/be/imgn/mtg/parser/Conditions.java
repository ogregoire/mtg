package be.imgn.mtg.parser;

import static be.imgn.gaia.core.collect.Sets.setCopy;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.ActivationLimit;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Comparison;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** What must be true for an ability to work. */
final class Conditions {
    static final Set<TurnPart> WHOLE_TURN = setCopy(EnumSet.allOf(TurnPart.class));

    /** A land with two land types, such as "Urza's Mine". */
    @Rule("205.3i")
    static final Parser<ObjectFilter> URZAS = string("Urza's")
            .then(Types.SUBTYPE)
            .map(type ->
                    Nouns.allOf(List.of(new ObjectFilter.OfSubtype(LandType.URZAS), new ObjectFilter.OfSubtype(type))));

    static final Parser<Condition> CONDITION = Parser.<Condition>anyOf(
            phrase("you control no").then(Nouns.PERMANENT).map(filter -> controlled(filter, Comparison.EQUAL, 0)),
            sequence(
                    phrase("you control an").then(URZAS),
                    phrase("and an").then(URZAS),
                    (first, second) -> new Condition.AllOf(List.of(
                            controlled(first, Comparison.AT_LEAST, 1), controlled(second, Comparison.AT_LEAST, 1)))),
            phrase("you control an", "you control a")
                    .then(Nouns.PERMANENT)
                    .map(filter -> controlled(filter, Comparison.AT_LEAST, 1)),
            References.THIS
                    .then(phrase("is untapped"))
                    .thenReturn(new Condition.Matches(
                            new Selection.This(), new ObjectFilter.Not(ObjectFilter.State.TAPPED))),
            References.THIS
                    .then(phrase("is tapped"))
                    .thenReturn(new Condition.Matches(new Selection.This(), ObjectFilter.State.TAPPED)),
            phrase("you have")
                    .then(Amounts.NUMBER)
                    .followedBy(phrase("or less life"))
                    .map(amount -> new Condition.Compare(
                            new Amount.LifeTotal(new Selection.You()), Comparison.AT_MOST, amount)),
            phrase("it's your turn").thenReturn(during(WHOLE_TURN)));

    @Rule("602.1b")
    static final Parser<ActivationLimit> LIMIT = phrase("Activate only")
            .then(Parser.<ActivationLimit>anyOf(
                    phrase("as a sorcery").thenReturn(new ActivationLimit.AsSorcery()),
                    phrase("once each turn").thenReturn(new ActivationLimit.TimesEachTurn(1)),
                    phrase("during your turn").thenReturn(new ActivationLimit.OnlyIf(during(WHOLE_TURN))),
                    phrase("during your upkeep")
                            .thenReturn(new ActivationLimit.OnlyIf(during(Set.of(TurnPart.UPKEEP)))),
                    phrase("if").then(CONDITION).map(ActivationLimit.OnlyIf::new)))
            .followedBy(".");

    private Conditions() {}

    private static Condition during(Set<TurnPart> parts) {
        return new Condition.During(parts, new Selection.You());
    }

    private static Condition controlled(ObjectFilter filter, Comparison comparison, int number) {
        var yours = Nouns.allOf(List.of(filter, new ObjectFilter.ControlledBy(new Selection.You())));
        return new Condition.Compare(
                new Amount.Count(new Objects(Zone.BATTLEFIELD, yours)), comparison, Amount.of(number));
    }
}
