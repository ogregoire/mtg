package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Modification;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.function.Function;

/** The effects of static abilities. */
@Rule("113.3d")
final class Statics {
    static final ObjectFilter ANY = new ObjectFilter.Any();

    static final Parser<Selection.OfObjects> SUBJECT = Parser.anyOf(
            References.THIS.thenReturn(new Selection.This()),
            References.ATTACHED,
            anyOf(opening("all").then(Nouns.PERMANENT), Nouns.PERMANENT)
                    .map(filter -> new Selection.Every(new Objects(Zone.BATTLEFIELD, filter))));

    static final Parser<Continuous> CHANGES = sequence(SUBJECT, Changes.CHANGES, Continuous.Modify::new);

    @Rule({"208.2a", "604.3"})
    static final Parser<Continuous> DEFINED_SIZE = References.THIS
            .then(string("'s"))
            .then(phrase("power and toughness are each equal to"))
            .then(Amounts.THE_NUMBER_OF)
            .map(number -> new Continuous.Modify(
                    new Selection.This(), List.of(new Modification.SetPowerToughness(number, number))));

    @Rule({"508.1c", "508.1d", "509.1b"})
    static final Parser<Continuous> COMBAT = sequence(
            SUBJECT.map(Statics::filter),
            Parser.<Function<ObjectFilter, Continuous>>anyOf(
                    phrase("can't be blocked except by")
                            .then(Nouns.PERMANENT)
                            .map(blockers ->
                                    attackers -> new Continuous.CantBlock(new ObjectFilter.Not(blockers), attackers)),
                    phrase("can't be blocked by")
                            .then(Nouns.PERMANENT)
                            .map(blockers -> attackers -> new Continuous.CantBlock(blockers, attackers)),
                    phrase("can't be blocked").thenReturn(attackers -> new Continuous.CantBlock(ANY, attackers)),
                    phrase("can't block")
                            .then(Nouns.PERMANENT)
                            .map(attackers -> blockers -> new Continuous.CantBlock(blockers, attackers)),
                    phrase("can't block").thenReturn(blockers -> new Continuous.CantBlock(blockers, ANY)),
                    phrase("can't attack").thenReturn(Continuous.CantAttack::new),
                    phrase("attacks each combat if able", "attack each combat if able")
                            .thenReturn(Continuous.MustAttack::new)),
            (creatures, restriction) -> restriction.apply(creatures));

    @Rule("613.1b")
    static final Parser<Continuous> CONTROL = opening("you control")
            .then(References.ATTACHED)
            .map(attached ->
                    new Continuous.Modify(attached, List.of(new Modification.ChangeController(new Selection.You()))));

    @Rule("614.1d")
    static final Parser<Continuous> ENTERS_TAPPED = References.THIS
            .then(phrase("enters tapped"))
            .thenReturn(new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()), new Replacement.EnterTapped(), Uses.ALWAYS));

    @Rule("614.1c")
    static final Parser<Continuous> ENTERS_WITH_COUNTERS = References.THIS
            .then(phrase("enters with"))
            .then(sequence(
                    anyOf(phrase("a").thenReturn(Amount.of(1)), Amounts.NUMBER),
                    Clauses.COUNTER.followedBy(phrase("counters on it", "counter on it")),
                    (amount, kind) -> new Continuous.Replace(
                            EventPattern.enters(ObjectFilter.self()),
                            new Replacement.EnterWithCounters(amount, kind),
                            Uses.ALWAYS)));

    @Rule("305.2")
    static final Parser<Continuous> LAND_PLAYS = phrase("You may play an additional land on each of your turns")
            .thenReturn(new Continuous.AdditionalLandPlays(new Selection.You(), Amount.of(1)));

    static final Parser<Continuous> EFFECT =
            anyOf(LAND_PLAYS, CONTROL, ENTERS_TAPPED, ENTERS_WITH_COUNTERS, DEFINED_SIZE, CHANGES, COMBAT);

    static final Parser<Ability> STATIC = Parser.<Ability>anyOf(
                    sequence(
                            phrase("As long as").then(Conditions.CONDITION).followedBy(","),
                            EFFECT,
                            Ability.Static::new),
                    EFFECT.map(effect -> new Ability.Static(new Condition.Always(), effect)))
            .followedBy(".");

    private Statics() {}

    private static ObjectFilter filter(Selection.OfObjects objects) {
        return objects instanceof Selection.Every(var every) ? every.filter() : new ObjectFilter.Among(objects);
    }
}
