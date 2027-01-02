package be.imgn.mtg.parser;

import static be.imgn.mtg.parser.Words.opening;
import static be.imgn.mtg.parser.Words.phrase;
import static com.google.common.labs.parse.Parser.anyOf;
import static com.google.common.labs.parse.Parser.sequence;
import static com.google.common.labs.parse.Parser.string;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.oracle.effect.Continuous;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.effect.Prevented;
import be.imgn.mtg.oracle.effect.Replacement;
import be.imgn.mtg.oracle.effect.Uses;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.mana.ColorChoice;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Selection;
import be.imgn.mtg.oracle.select.Zone;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Duration;
import com.google.common.labs.parse.Parser;
import java.util.List;

/** How effects prevent and redirect damage. */
@Rule("615.1a")
final class DamageClauses {
    /** A source that a player chooses, as in "a red source of your choice". */
    @Rule({"609.7a", "615.9"})
    static final ObjectFilter CHOSEN_SOURCE = ObjectFilter.among(new Selection.ChosenSource());

    static final Parser<String> OF_YOUR_CHOICE = phrase("source of your choice");

    static final Parser<ObjectFilter> SOURCE_OF_CHOICE = phrase("a")
            .then(anyOf(
                    Nouns.COLOR.<ObjectFilter>map(ObjectFilter.OfColor::new).followedBy(OF_YOUR_CHOICE),
                    OF_YOUR_CHOICE.then(Parser.<ObjectFilter>anyOf(
                                    phrase("of the chosen color")
                                            .thenReturn(new ObjectFilter.OfColor(new ColorChoice.ChosenColor())),
                                    Nouns.LIKE_EXILED)
                            .orElse(new ObjectFilter.Any()))));

    /** The damage that an effect changes before it is dealt. */
    @Rule({"614.9", "615.1"})
    static final Parser<String> WOULD_BE_DEALT = phrase("damage that would be dealt");

    /** What happens to the damage that the sentence began with, after "the next time … would deal damage". */
    @Rule("615.1a")
    static final Parser<String> PREVENT_THAT = string(",").then(phrase("prevent that damage"));

    /** What is prevented of all the damage that would be dealt this turn: the damage to objects, or of a source. */
    @Rule({"609.7a", "615.1a"})
    static final Parser<Phrase<List<Effect>>> ALL_DAMAGE = WOULD_BE_DEALT
            .followedBy(Words.THIS_TURN)
            .then(Parser.<Phrase<List<Effect>>>anyOf(
                    phrase("to")
                            .then(References.OBJECTS)
                            .map(objects -> objects.map(recipients -> List.of(preventing(
                                    new EventPattern.DealsDamage(
                                            new ObjectFilter.Any(),
                                            new Objects(Zone.BATTLEFIELD, ObjectFilter.among(recipients)),
                                            DamageKind.ANY),
                                    new Prevented.All())))),
                    phrase("by")
                            .then(SOURCE_OF_CHOICE)
                            .map(filter -> Phrase.of(List.of(
                                    new Effect.ChooseSource(new Selection.You(), filter),
                                    preventing(
                                            new EventPattern.DealsDamage(
                                                    CHOSEN_SOURCE, DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                                            new Prevented.All()))))));

    /** What is prevented, after "prevent": the next damage to a target, or all damage of a kind. */
    @Rule("615.1a")
    static final Parser<Phrase<List<Effect>>> PREVENT = opening("prevent")
            .then(Parser.<Phrase<List<Effect>>>anyOf(
                    sequence(
                            phrase("the next").then(Amounts.NUMBER).followedBy(WOULD_BE_DEALT.followedBy(phrase("to"))),
                            References.ANY_TARGET.followedBy(Words.THIS_TURN),
                            (amount, target) -> target.map(protectedTarget -> List.of(preventing(
                                    dealtTo((Selection.Subject) protectedTarget), new Prevented.Total(amount))))),
                    phrase("all")
                            .then(Parser.<Phrase<List<Effect>>>anyOf(
                                    phrase("combat")
                                            .then(WOULD_BE_DEALT)
                                            .followedBy(Words.THIS_TURN)
                                            .thenReturn(Phrase.of(List.of(preventing(
                                                    new EventPattern.DealsDamage(
                                                            new ObjectFilter.Any(),
                                                            DamageRecipients.Anything.ANYTHING,
                                                            DamageKind.COMBAT),
                                                    new Prevented.All())))),
                                    ALL_DAMAGE))));

    /** The next damage of a source that is chosen as the prevention effect is created, after "the next time". */
    @Rule({"609.7a", "615.1a"})
    static final Parser<Phrase<List<Effect>>> FROM_SOURCE = SOURCE_OF_CHOICE
            .followedBy(phrase("would deal damage to you")
                    .followedBy(Words.THIS_TURN)
                    .followedBy(PREVENT_THAT))
            .map(filter -> Phrase.of(List.of(
                    new Effect.ChooseSource(new Selection.You(), filter),
                    new Effect.Apply(
                            new Continuous.Prevent(
                                    new EventPattern.DealsDamage(
                                            CHOSEN_SOURCE,
                                            new DamageRecipients.Players(new Selection.You()),
                                            DamageKind.ANY),
                                    new Prevented.All(),
                                    Uses.ONCE),
                            Duration.Fixed.UNTIL_END_OF_TURN))));

    /** What happens right after damage was prevented, which can refer to how much that was. */
    @Rule("615.5")
    static final Parser<Effect> AFTERWARDS = phrase("You gain life equal to the damage prevented this way")
            .thenReturn(new Effect.GainLife(new Selection.You(), new Amount.PreventedDamage()));

    /** The next damage that a target would deal, whatever it would be dealt to, after "the next time". */
    @Rule({"615.5", "615.8"})
    static final Parser<Phrase<List<Effect>>> FROM_TARGET = sequence(
            References.TARGET_OBJECT.followedBy(
                    phrase("would deal damage").followedBy(Words.THIS_TURN).followedBy(PREVENT_THAT)),
            string(".").then(AFTERWARDS).optional(),
            (target, then) -> target.map(source -> List.of(new Effect.Apply(
                    new Continuous.Prevent(
                            new EventPattern.DealsDamage(
                                    ObjectFilter.among(source), DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                            new Prevented.All(),
                            Uses.ONCE,
                            then.stream().toList()),
                    Duration.Fixed.UNTIL_END_OF_TURN))));

    /** The next time that damage would be dealt by a source, after "the". */
    @Rule("615.1a")
    static final Parser<Phrase<List<Effect>>> NEXT_TIME = phrase("next time").then(anyOf(FROM_SOURCE, FROM_TARGET));

    /** Damage that is dealt to another object instead, after "all". */
    @Rule("614.9")
    static final Parser<Phrase<List<Effect>>> REDIRECTED = sequence(
            WOULD_BE_DEALT
                    .followedBy(phrase("to"))
                    .then(References.TARGET_OBJECT)
                    .followedBy(Words.THIS_TURN),
            phrase("by").then(SOURCE_OF_CHOICE),
            phrase("is dealt to").then(References.THIS_OBJECT).followedBy(phrase("instead")),
            (target, filter, recipient) -> scope -> {
                var pattern = new EventPattern.DealsDamage(
                        CHOSEN_SOURCE,
                        new Objects(Zone.BATTLEFIELD, ObjectFilter.among(target.in(scope))),
                        DamageKind.ANY);
                return List.of(
                        new Effect.ChooseSource(new Selection.You(), filter),
                        new Effect.Apply(
                                new Continuous.Replace(
                                        pattern, new Replacement.RedirectDamage(recipient.in(scope)), Uses.ALWAYS),
                                Duration.Fixed.UNTIL_END_OF_TURN));
            });

    private DamageClauses() {}

    /** Damage to a target that can be an object or a player. */
    @Rule("115.4")
    private static EventPattern dealtTo(Selection.Subject target) {
        return new EventPattern.DealsDamage(new ObjectFilter.Any(), target, DamageKind.ANY);
    }

    private static Effect preventing(EventPattern damage, Prevented amount) {
        return new Effect.Apply(new Continuous.Prevent(damage, amount, Uses.ALWAYS), Duration.Fixed.UNTIL_END_OF_TURN);
    }
}
