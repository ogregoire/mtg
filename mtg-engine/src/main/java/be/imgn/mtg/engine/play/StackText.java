package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.ability.KeywordAbility;
import be.imgn.mtg.oracle.ability.Target;
import be.imgn.mtg.oracle.select.Mention;
import be.imgn.mtg.oracle.type.CardType;
import be.imgn.mtg.oracle.value.Amount;
import be.imgn.mtg.oracle.value.Quantity;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a spell or ability on the stack does.
 *
 * @param choice how many modes its controller chooses, or empty if it is not modal
 * @param modes its modes, or all its instructions
 */
@Rule({"112.1", "303.4a", "700.2"})
record StackText(Optional<Quantity> choice, List<Instructions.Plain> modes) {
    private static final Set<CardType> INSTRUCTIONS = Set.of(CardType.INSTANT, CardType.SORCERY);

    StackText {
        modes = List.copyOf(modes);
    }

    static StackText of(ObjectView object) {
        if (object.object().nature() instanceof Nature.StackAbility ability) {
            return ofParagraphs(List.of(ability.instructions()));
        }
        var characteristics = object.characteristics();
        if (isPermanentSpell(object)) {
            var enchants = characteristics
                    .keywords(KeywordAbility.Enchant.class)
                    .<Mention>map(enchant -> new Target(Amount.of(1), enchant.target()))
                    .toList();
            if (enchants.size() > 1) {
                throw new UnsupportedElementException(enchants);
            }
            return new StackText(Optional.empty(), List.of(new Instructions.Plain(enchants, List.of())));
        }
        return ofParagraphs(characteristics
                .abilitiesOf(Ability.Spell.class)
                .map(Ability.Spell::instructions)
                .toList());
    }

    @Rule({"112.1", "608.3"})
    static boolean isPermanentSpell(ObjectView object) {
        return object.object().nature() instanceof Nature.Card
                && object.characteristics().types().cardTypes().stream().noneMatch(INSTRUCTIONS::contains);
    }

    /** Several paragraphs are followed one after the other, unless one of them is modal. */
    @Rule("608.2c")
    private static StackText ofParagraphs(List<Instructions> paragraphs) {
        if (paragraphs.size() == 1 && paragraphs.getFirst() instanceof Instructions.Modal modal) {
            return new StackText(Optional.of(modal.quantity()), modal.modes());
        }
        return new StackText(
                Optional.empty(),
                paragraphs.stream()
                        .map(paragraph -> switch (paragraph) {
                            case Instructions.Plain plain -> plain;
                            case Instructions.Modal modal -> throw new UnsupportedElementException(modal);
                        })
                        .toList());
    }
}
