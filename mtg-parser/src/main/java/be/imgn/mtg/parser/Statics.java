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
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.type.LandType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Condition;
import com.google.common.labs.parse.Parser;
import java.util.List;
import java.util.Set;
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
            .then(Parser.<Modification>anyOf(
                    phrase("power and toughness are each equal to")
                            .then(Amounts.THE_NUMBER_OF)
                            .map(number -> new Modification.SetPowerToughness(number, number)),
                    phrase("power is equal to")
                            .then(Amounts.THE_NUMBER_OF)
                            .followedBy(phrase("and its toughness is equal to that number plus 1"))
                            .map(number -> new Modification.SetPowerToughness(
                                    number, new Amount.Sum(List.of(number, Amount.of(1))))),
                    phrase("power is equal to").then(Amounts.THE_NUMBER_OF).map(Modification.SetPower::new)))
            .map(size -> new Continuous.Modify(new Selection.This(), List.of(size)));

    /** What a permanent is besides its other types, as in "is a 5/6 green Treefolk creature that's still a land". */
    @Rule({"205.1b", "613.1d"})
    static final Parser<Continuous> ANIMATION = sequence(
            SUBJECT.followedBy(phrase("is a", "is an")),
            Changes.CREATURE.followedBy(phrase("that's still a")).followedBy(Nouns.TYPE),
            Continuous.Modify::new);

    @Rule({"105.3", "607.2d"})
    static final Parser<Continuous> CHOSEN_COLOR = SUBJECT.followedBy(phrase("are the chosen color"))
            .map(objects -> new Continuous.Modify(objects, List.of(new Modification.SetChosenColor())));

    @Rule({"607.2d", "614.12"})
    static final Parser<Continuous> CHOICE = phrase("As")
            .then(References.THIS)
            .then(phrase("enters, choose a"))
            .then(anyOf(
                    phrase("color").thenReturn(Characteristic.COLOR),
                    phrase("creature type").thenReturn(Characteristic.CREATURE_TYPE)))
            .map(chosen -> new Continuous.Replace(
                    EventPattern.enters(ObjectFilter.self()), new Replacement.ChooseAsItEnters(chosen), Uses.ALWAYS));

    @Rule("702.18a")
    static final Parser<Continuous> SHROUD =
            phrase("You have shroud").thenReturn(new Continuous.PlayersCantBeTargeted(new Selection.You(), ANY));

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

    @Rule("402.2")
    static final Parser<Continuous> HAND_SIZE =
            phrase("You have no maximum hand size").thenReturn(new Continuous.NoMaximumHandSize(new Selection.You()));

    @Rule("502.3")
    static final Parser<Continuous> UNTAPPING = SUBJECT.map(Statics::filter)
            .followedBy(phrase(
                    "don't untap during their controllers' untap steps",
                    "doesn't untap during its controller's untap step",
                    "doesn't untap during your untap step"))
            .map(Continuous.DoesntUntap::new);

    @Rule({"101.2", "109.2b"})
    static final Parser<Continuous> COUNTERING = anyOf(References.THIS.thenReturn(ObjectFilter.self()), Nouns.SPELL)
            .followedBy(phrase("can't be countered"))
            .map(Continuous.CantBeCountered::new);

    /** A static ability that instants and sorceries can also have. */
    @Rule({"113.6g", "701.6a"})
    static final Parser<Ability> THIS_CANT_BE_COUNTERED = References.THIS
            .followedBy(phrase("can't be countered"))
            .followedBy(".")
            .thenReturn(
                    new Ability.Static(new Condition.Always(), new Continuous.CantBeCountered(ObjectFilter.self())));

    static final Parser<Continuous> DAMAGE_REPLACEMENT = phrase("If a source would deal damage to")
            .then(Parser.<Continuous>anyOf(
                    phrase("you, prevent")
                            .then(Amounts.NUMBER)
                            .followedBy(phrase("of that damage"))
                            .map(amount -> new Continuous.Replace(
                                    new EventPattern.DamageToPlayer(ANY, new Selection.You(), DamageKind.ANY),
                                    new Replacement.PreventSomeDamage(amount),
                                    Uses.ALWAYS)),
                    phrase("a permanent or player, it deals double that damage to that permanent or player instead")
                            .thenReturn(new Continuous.Replace(
                                    DamageClauses.dealtToAnything(DamageKind.ANY),
                                    new Replacement.MultiplyDamage(2),
                                    Uses.ALWAYS))));

    @Rule("305.7")
    static final Parser<Continuous> LAND_TYPES = sequence(
            SUBJECT.followedBy(phrase("are")),
            anyOf(
                    phrase("Plains").thenReturn(LandType.PLAINS),
                    phrase("Islands").thenReturn(LandType.ISLAND),
                    phrase("Swamps").thenReturn(LandType.SWAMP),
                    phrase("Mountains").thenReturn(LandType.MOUNTAIN),
                    phrase("Forests").thenReturn(LandType.FOREST)),
            (lands, type) -> new Continuous.Modify(lands, List.of(new Modification.SetBasicLandTypes(Set.of(type)))));

    static final Parser<Continuous> EFFECT = anyOf(
            LAND_PLAYS,
            HAND_SIZE,
            DAMAGE_REPLACEMENT,
            CONTROL,
            ENTERS_TAPPED,
            ENTERS_WITH_COUNTERS,
            DEFINED_SIZE,
            ANIMATION,
            CHOSEN_COLOR,
            CHOICE,
            SHROUD,
            CHANGES,
            UNTAPPING,
            COUNTERING,
            LAND_TYPES,
            COMBAT);

    /** One sentence that forbids both attacking and blocking, or both blocking and being blocked. */
    @Rule({"508.1c", "509.1b"})
    static final Parser<List<Continuous>> TWO_RESTRICTIONS = sequence(
            SUBJECT.map(Statics::filter),
            Parser.<Function<ObjectFilter, List<Continuous>>>anyOf(
                    phrase("can't attack or block")
                            .thenReturn(creatures -> List.of(
                                    new Continuous.CantAttack(creatures), new Continuous.CantBlock(creatures, ANY))),
                    phrase("can't block or be blocked by")
                            .then(Nouns.PERMANENT)
                            .map(others -> creatures -> List.of(
                                    new Continuous.CantBlock(creatures, others),
                                    new Continuous.CantBlock(others, creatures)))),
            (creatures, restrictions) -> restrictions.apply(creatures));

    static final Parser<List<Continuous>> EFFECTS = anyOf(TWO_RESTRICTIONS, EFFECT.map(List::of));

    static final Parser<Ability> STATIC = Parser.<Ability>anyOf(
                    sequence(
                            phrase("As long as").then(Conditions.CONDITION).followedBy(","),
                            EFFECTS,
                            Ability.Static::new),
                    EFFECTS.map(effects -> new Ability.Static(new Condition.Always(), effects)))
            .followedBy(".");

    private Statics() {}

    private static ObjectFilter filter(Selection.OfObjects objects) {
        return objects instanceof Selection.Every(var every) ? every.filter() : new ObjectFilter.Among(objects);
    }
}
