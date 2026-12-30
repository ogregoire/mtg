package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.PlayerGroup;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.value.Characteristic;
import be.imgn.mtg.oracle.value.Duration;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** How effects prevent and redirect damage. */
@Rule("615.1a")
final class DamageClauses {
    @Rule("615.1a")
    static final Parser<Phrase<Effect>> PREVENTION = opening("prevent")
            .then(anyOf(
                    sequence(
                            phrase("the next").then(Amounts.NUMBER).followedBy(phrase("damage that would be dealt to")),
                            References.ANY_TARGET.followedBy(Words.THIS_TURN),
                            (amount, target) -> target.map(protectedTarget -> preventing(
                                    dealtTo((Selection.Target) protectedTarget),
                                    new Replacement.PreventNextDamage(amount)))),
                    phrase("all combat damage that would be dealt this turn")
                            .thenReturn(Phrase.of(
                                    preventing(dealtToAnything(DamageKind.COMBAT), new Replacement.PreventDamage()))),
                    phrase("all damage that would be dealt this turn to")
                            .then(References.OBJECTS)
                            .map(objects -> objects.map(recipients -> preventing(
                                    new EventPattern.DamageToObject(
                                            new ObjectFilter.Any(), new ObjectFilter.Among(recipients), DamageKind.ANY),
                                    new Replacement.PreventDamage())))));

    /** A source that a player chooses, as in "a red source of your choice". */
    @Rule({"609.7a", "615.9"})
    static final Parser<ObjectFilter> SOURCE_OF_CHOICE = phrase("a")
            .then(anyOf(
                    Nouns.COLOR
                            .<ObjectFilter>map(ObjectFilter.OfColor::new)
                            .followedBy(phrase("source of your choice")),
                    phrase("source of your choice of the chosen color")
                            .thenReturn(new ObjectFilter.OfChosen(Characteristic.COLOR)),
                    phrase("source of your choice").thenReturn(new ObjectFilter.Any())));

    static final Parser<Phrase<List<Effect>>> PREVENT_FROM_SOURCE = opening("the next time")
            .then(SOURCE_OF_CHOICE)
            .followedBy(phrase("would deal damage to you this turn, prevent that damage"))
            .map(filter -> Phrase.of(List.of(
                    new Effect.ChooseSource(new Selection.You(), filter),
                    new Effect.Apply(
                            new Continuous.Replace(
                                    new EventPattern.DamageToPlayer(
                                            chosen(filter), new Selection.You(), DamageKind.ANY),
                                    new Replacement.PreventDamage(),
                                    Uses.ONCE),
                            Duration.Fixed.UNTIL_END_OF_TURN))));

    @Rule("614.9")
    static final Parser<Phrase<List<Effect>>> REDIRECT = sequence(
            opening("all damage that would be dealt to")
                    .then(References.TARGET_OBJECT)
                    .followedBy(Words.THIS_TURN),
            phrase("by").then(SOURCE_OF_CHOICE),
            phrase("is dealt to").then(References.THIS_OBJECT).followedBy(phrase("instead")),
            (target, filter, recipient) -> scope -> {
                var pattern = new EventPattern.DamageToObject(
                        chosen(filter), new ObjectFilter.Among(target.in(scope)), DamageKind.ANY);
                return List.of(
                        new Effect.ChooseSource(new Selection.You(), filter),
                        preventing(pattern, new Replacement.RedirectDamage(recipient.in(scope))));
            });

    private DamageClauses() {}

    private static ObjectFilter chosen(ObjectFilter filter) {
        return Nouns.allOf(List.of(filter, new ObjectFilter.Among(new Selection.ChosenSource())));
    }

    @Rule("120.1")
    static EventPattern dealtToAnything(DamageKind kind) {
        return new EventPattern.AnyOf(List.of(
                new EventPattern.DamageToObject(new ObjectFilter.Any(), new ObjectFilter.Any(), kind),
                new EventPattern.DamageToPlayer(new ObjectFilter.Any(), new Selection.Each(PlayerGroup.ALL), kind)));
    }

    /** Damage to a target that can be an object or a player. */
    @Rule("115.4")
    private static EventPattern dealtTo(Selection.Target target) {
        return new EventPattern.AnyOf(List.of(
                new EventPattern.DamageToObject(new ObjectFilter.Any(), new ObjectFilter.Among(target), DamageKind.ANY),
                new EventPattern.DamageToPlayer(new ObjectFilter.Any(), target, DamageKind.ANY)));
    }

    private static Effect preventing(EventPattern damage, Replacement prevention) {
        return new Effect.Apply(
                new Continuous.Replace(damage, prevention, Uses.ALWAYS), Duration.Fixed.UNTIL_END_OF_TURN);
    }
}
