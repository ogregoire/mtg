package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.Question;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/** Which mana a player adds, once the player chose what the card leaves open. */
@Rule({"106.4", "106.5"})
final class ManaProduction {
    private ManaProduction() {}

    static List<ManaType> of(ProducedMana mana, PlayerId player, Resolution resolution) {
        var context = resolution.context();
        return switch (mana) {
            case ProducedMana.Symbols symbols -> printed(symbols, player, resolution);
            case ProducedMana.OneOf one -> oneOf(one, player, resolution);
            case ProducedMana.AnyOneColor any ->
                sameType(resolution.count(any.amount()), ProducibleMana.types(any, context), player, resolution);
            case ProducedMana.AnyColorProducibleBy by ->
                sameType(resolution.count(by.amount()), ProducibleMana.types(by, context), player, resolution);
            case ProducedMana.AnyCombination combination -> {
                var types = ProducibleMana.types(combination, context);
                var added = new ArrayList<ManaType>();
                for (var i = 0; i < resolution.count(combination.amount()); i++) {
                    added.addAll(sameType(1, types, player, resolution));
                }
                yield added;
            }
            case ProducedMana.ForEach each ->
                repeated(resolution.count(each.count()), () -> of(each.mana(), player, resolution));
            case ProducedMana.AmountOf amountOf ->
                repeated(resolution.count(amountOf.amount()), () -> printed(amountOf.mana(), player, resolution));
            case ProducedMana.AnyTypeProducedBy by ->
                sameType(resolution.count(by.amount()), ProducibleMana.types(by, context), player, resolution);
            case ProducedMana.OfColor _, ProducedMana.DifferentColors _, ProducedMana.AnyTypeProducibleBy _ ->
                throw new UnsupportedElementException(mana);
        };
    }

    /** Adds mana several times, with its choices each time. */
    private static List<ManaType> repeated(int times, Supplier<List<ManaType>> once) {
        var added = new ArrayList<ManaType>();
        for (var i = 0; i < times; i++) {
            added.addAll(once.get());
        }
        return added;
    }

    /** A choice between single symbols is a choice of a type of mana. */
    private static List<ManaType> oneOf(ProducedMana.OneOf mana, PlayerId player, Resolution resolution) {
        var asker = resolution.resolver().asker();
        if (mana.options().stream().allMatch(option -> option.symbols().size() == 1)) {
            var types = mana.options().stream()
                    .map(option -> option.symbols().getFirst())
                    .toList();
            return sameType(1, types, player, resolution);
        }
        return printed(asker.chooseOne(player, Question.MANA_TYPE, mana.options()), player, resolution);
    }

    /** Each printed symbol is a type of mana with nothing else to choose. */
    private static List<ManaType> printed(ProducedMana.Symbols mana, PlayerId player, Resolution resolution) {
        return mana.symbols().stream()
                .flatMap(symbol -> sameType(1, List.of(symbol), player, resolution).stream())
                .toList();
    }

    /** With no type to choose from, no mana is added. */
    @Rule("106.5")
    private static List<ManaType> sameType(
            int amount, Collection<ManaType> types, PlayerId player, Resolution resolution) {
        if (amount <= 0 || types.isEmpty()) {
            return List.of();
        }
        var options = types.stream().distinct().sorted().toList();
        var type = resolution.resolver().asker().chooseOne(player, Question.MANA_TYPE, options);
        var added = new ArrayList<ManaType>();
        for (var i = 0; i < amount; i++) {
            added.add(type);
        }
        return added;
    }
}
