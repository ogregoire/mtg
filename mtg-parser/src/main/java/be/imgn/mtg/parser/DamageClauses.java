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
    @Rule("615.1a")
    static final Parser<Phrase<Effect>> PREVENTION = opening("prevent")
            .then(anyOf(
                    sequence(
                            phrase("the next").then(Amounts.NUMBER).followedBy(phrase("damage that would be dealt to")),
                            References.ANY_TARGET.followedBy(Words.THIS_TURN),
                            (amount, target) -> target.map(protectedTarget -> preventing(
                                    dealtTo((Selection.Subject) protectedTarget), new Prevented.Total(amount)))),
                    phrase("all")
                            .then(anyOf(
                                    phrase("combat damage that would be dealt this turn")
                                            .thenReturn(Phrase.of(preventing(
                                                    new EventPattern.DealsDamage(
                                                            new ObjectFilter.Any(),
                                                            DamageRecipients.Anything.ANYTHING,
                                                            DamageKind.COMBAT),
                                                    new Prevented.All()))),
                                    phrase("damage that would be dealt this turn to")
                                            .then(References.OBJECTS)
                                            .map(objects -> objects.map(recipients -> preventing(
                                                    new EventPattern.DealsDamage(
                                                            new ObjectFilter.Any(),
                                                            new Objects(
                                                                    Zone.BATTLEFIELD, ObjectFilter.among(recipients)),
                                                            DamageKind.ANY),
                                                    new Prevented.All())))))));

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

    /** All the damage of a source that is chosen as the prevention effect is created. */
    @Rule({"609.7a", "615.1a"})
    static final Parser<Phrase<List<Effect>>> PREVENT_ALL_FROM_SOURCE = opening(
                    "prevent all damage that would be dealt this turn by")
            .then(SOURCE_OF_CHOICE)
            .map(filter -> Phrase.of(List.of(
                    new Effect.ChooseSource(new Selection.You(), filter),
                    preventing(
                            new EventPattern.DealsDamage(
                                    CHOSEN_SOURCE, DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                            new Prevented.All()))));

    static final Parser<Phrase<List<Effect>>> PREVENT_FROM_SOURCE = opening("the next time")
            .then(SOURCE_OF_CHOICE)
            .followedBy(phrase("would deal damage to you this turn, prevent that damage"))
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

    /** The next damage that a target would deal, whatever it would be dealt to. */
    @Rule({"615.5", "615.8"})
    static final Parser<Phrase<List<Effect>>> PREVENT_FROM_TARGET = sequence(
            opening("the next time")
                    .then(References.TARGET_OBJECT)
                    .followedBy(phrase("would deal damage this turn, prevent that damage")),
            string(".").then(AFTERWARDS).optional(),
            (target, then) -> target.map(source -> List.of(new Effect.Apply(
                    new Continuous.Prevent(
                            new EventPattern.DealsDamage(
                                    ObjectFilter.among(source), DamageRecipients.Anything.ANYTHING, DamageKind.ANY),
                            new Prevented.All(),
                            Uses.ONCE,
                            then.stream().toList()),
                    Duration.Fixed.UNTIL_END_OF_TURN))));

    @Rule("614.9")
    static final Parser<Phrase<List<Effect>>> REDIRECT = sequence(
            opening("all damage that would be dealt to")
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
