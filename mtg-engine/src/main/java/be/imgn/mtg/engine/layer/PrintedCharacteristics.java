package be.imgn.mtg.engine.layer;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.Characteristics;
import be.imgn.mtg.engine.state.HeldAbility;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.WrittenAbility;
import be.imgn.mtg.oracle.card.CardDefinition;
import be.imgn.mtg.oracle.card.Layout;
import be.imgn.mtg.oracle.card.Named;
import be.imgn.mtg.oracle.card.PrintedCost;
import be.imgn.mtg.oracle.card.PrintedNumber;
import be.imgn.mtg.oracle.card.Stats;
import be.imgn.mtg.oracle.effect.TokenDefinition;
import be.imgn.mtg.oracle.effect.TokenName;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.type.Subtype;
import be.imgn.mtg.oracle.type.TypeLine;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/** Finds the characteristics that an object starts with, before any continuous effect. */
@Rule("613.1")
final class PrintedCharacteristics {
    /** An ability on the stack has no characteristics besides its text. */
    @Rule("405.4")
    private static final Characteristics ABILITY = new Characteristics(
            Set.of(),
            new PrintedCost.None(),
            Set.of(),
            new TypeLine(Set.of(), Set.of(), Set.of()),
            List.of(),
            OptionalInt.empty(),
            OptionalInt.empty());

    private PrintedCharacteristics() {}

    static Characteristics of(Nature nature) {
        return switch (nature) {
            case Nature.Card card -> of(card.definition());
            case Nature.Token token -> of(token.definition());
            case Nature.StackAbility _ -> ABILITY;
        };
    }

    private static Characteristics of(CardDefinition definition) {
        if (!(definition.layout() instanceof Layout.Normal normal)) {
            throw new UnsupportedElementException(definition.layout());
        }
        var face = normal.face();
        return new Characteristics(
                Set.of(face.name()),
                face.cost(),
                colors(face.cost(), face.colorIndicator()),
                face.types(),
                held(face.abilities()),
                power(face.stats()),
                toughness(face.stats()));
    }

    @Rule({"111.3", "202.1b"})
    private static Characteristics of(TokenDefinition token) {
        return new Characteristics(
                Set.of(name(token)),
                new PrintedCost.None(),
                token.colors(),
                token.types(),
                held(token.abilities()),
                power(token.stats()),
                toughness(token.stats()));
    }

    @Rule("111.4")
    private static Named name(TokenDefinition token) {
        return switch (token.name()) {
            case TokenName.Explicit explicit -> explicit.name();
            case TokenName.FromSubtypes _ ->
                new Named(token.types().subtypes().stream()
                        .map(PrintedCharacteristics::text)
                        .collect(Collectors.joining(" ", "", " Token")));
        };
    }

    /** Returns a subtype as it is written. It cannot tell a space from a hyphen in subtypes of several words. */
    private static String text(Subtype subtype) {
        var name = subtype.toString();
        if (name.contains("_")) {
            throw new UnsupportedElementException(subtype);
        }
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    private static List<HeldAbility> held(List<WrittenAbility> abilities) {
        return abilities.stream().map(ability -> new HeldAbility(ability, 0)).toList();
    }

    @Rule({"105.2", "202.2", "202.2d", "202.2e"})
    private static Set<Color> colors(PrintedCost cost, Set<Color> indicator) {
        var colors = new LinkedHashSet<>(indicator);
        if (cost instanceof PrintedCost.Mana mana) {
            for (var symbol : mana.cost().symbols()) {
                colors.addAll(colors(symbol));
            }
        }
        return colors;
    }

    @Rule({"202.2a", "202.2d"})
    private static Set<Color> colors(ManaSymbol symbol) {
        return switch (symbol) {
            case ManaSymbol.Typed typed -> typed.type().colors();
            case ManaSymbol.Hybrid hybrid -> {
                var colors = new LinkedHashSet<>(hybrid.first().colors());
                colors.addAll(hybrid.second().colors());
                yield colors;
            }
            case ManaSymbol.GenericHybrid hybrid -> Set.of(hybrid.color());
            case ManaSymbol.Phyrexian phyrexian -> phyrexian.colors();
            case ManaSymbol.Generic _, ManaSymbol.Variable _, ManaSymbol.Snow _ -> Set.of();
        };
    }

    private static OptionalInt power(Stats stats) {
        return switch (stats) {
            case Stats.Creature creature -> OptionalInt.of(value(creature.power()));
            case Stats.None _ -> OptionalInt.empty();
            case Stats.Planeswalker _, Stats.Battle _ -> throw new UnsupportedElementException(stats);
        };
    }

    private static OptionalInt toughness(Stats stats) {
        return stats instanceof Stats.Creature creature
                ? OptionalInt.of(value(creature.toughness()))
                : OptionalInt.empty();
    }

    /** Returns a printed number. An ability defines the value of a star, which is 0 as long as it does not. */
    @Rule("208.2")
    private static int value(PrintedNumber number) {
        return switch (number) {
            case PrintedNumber.Fixed fixed -> fixed.value();
            case PrintedNumber.Star _ -> 0;
            case PrintedNumber.StarPlus star -> star.value();
            case PrintedNumber.Variable _ -> throw new UnsupportedElementException(number);
        };
    }
}
