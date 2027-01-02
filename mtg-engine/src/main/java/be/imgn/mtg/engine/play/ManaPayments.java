package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.game.ManaPayment;
import be.imgn.mtg.engine.state.PlayerState;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.mana.Color;
import be.imgn.mtg.oracle.mana.ManaCost;
import be.imgn.mtg.oracle.mana.ManaSymbol;
import be.imgn.mtg.oracle.mana.ManaType;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Finds the ways to pay mana costs. */
final class ManaPayments {
    private static final int PHYREXIAN_LIFE = 2;
    private static final ManaPayment NOTHING = new ManaPayment(Map.of(), 0);

    private ManaPayments() {}

    /** Returns every way to pay a cost with the mana in a pool. */
    @Rule({"107.4f", "119.4"})
    static List<ManaPayment> options(ManaCost cost, int x, PlayerState player) {
        return options(cost, x, player, EnumSet.allOf(ManaType.class), Set.of());
    }

    /**
     * Returns every way to pay a cost with the mana in a pool, when only some types of mana can be spent on X.
     *
     * @param onX the types of mana that can be spent on X
     * @param asAnyColor the types of mana that can be spent as though it were mana of any color
     */
    @Rule({"107.3a", "107.4f", "119.4", "601.2h", "609.4b"})
    static List<ManaPayment> options(
            ManaCost cost, int x, PlayerState player, Set<ManaType> onX, Set<ManaType> asAnyColor) {
        var forX = new EnumMap<ManaType, Integer>(ManaType.class);
        player.mana().forEach((type, amount) -> {
            if (onX.contains(type)) {
                forX.put(type, amount);
            }
        });
        var payments = Set.of(NOTHING);
        for (var symbol : cost.symbols()) {
            var pool = symbol == ManaSymbol.Special.X ? forX : player.mana();
            payments = payments.stream()
                    .flatMap(payment -> with(payment, symbol, x, new Pool(pool, asAnyColor)))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return payments.stream()
                .filter(payment -> payment.life() == 0 || payment.life() <= player.life())
                .toList();
    }

    @Rule({"107.4a", "107.4b", "107.4c", "107.4e", "107.4f"})
    private static Stream<ManaPayment> with(ManaPayment payment, ManaSymbol symbol, int x, Pool pool) {
        return switch (symbol) {
            case ManaSymbol.Generic generic -> any(payment, generic.amount(), pool.mana());
            case ManaSymbol.Special.X -> any(payment, x, pool.mana());
            case ManaType type -> of(payment, type, pool);
            case ManaSymbol.Hybrid hybrid -> oneOf(payment, hybrid.colors(), pool);
            case ManaSymbol.MonocoloredHybrid hybrid ->
                Stream.concat(oneOf(payment, hybrid.colors(), pool), with(payment, hybrid.other(), x, pool));
            case ManaSymbol.Phyrexian phyrexian ->
                Stream.concat(oneOf(payment, phyrexian.colors(), pool), life(payment));
            case ManaSymbol.Special.SNOW_MANA -> throw new UnsupportedElementException(symbol);
        };
    }

    private static Stream<ManaPayment> life(ManaPayment payment) {
        return Stream.of(new ManaPayment(payment.mana(), payment.life() + PHYREXIAN_LIFE));
    }

    private static Stream<ManaPayment> oneOf(ManaPayment payment, List<Color> colors, Pool pool) {
        return colors.stream().flatMap(color -> of(payment, ManaType.of(color), pool));
    }

    /**
     * Returns the ways to pay one mana of a type: with mana of that type or, for a color, with mana that can be spent
     * as though it were mana of any color. Colorless is a type of mana and not a color.
     */
    @Rule({"105.1", "106.1b", "609.4b"})
    private static Stream<ManaPayment> of(ManaPayment payment, ManaType type, Pool pool) {
        var types = new LinkedHashSet<ManaType>();
        types.add(type);
        if (type != ManaType.COLORLESS) {
            types.addAll(pool.asAnyColor());
        }
        return types.stream().flatMap(spent -> one(payment, spent, pool.mana()));
    }

    private static Stream<ManaPayment> any(ManaPayment payment, int amount, Map<ManaType, Integer> pool) {
        var payments = Set.of(payment);
        for (var i = 0; i < amount; i++) {
            payments = payments.stream()
                    .flatMap(partial -> pool.keySet().stream().flatMap(type -> one(partial, type, pool)))
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return payments.stream();
    }

    private static Stream<ManaPayment> one(ManaPayment payment, ManaType type, Map<ManaType, Integer> pool) {
        var spent = payment.mana().getOrDefault(type, 0);
        if (spent >= pool.getOrDefault(type, 0)) {
            return Stream.empty();
        }
        var more = new EnumMap<ManaType, Integer>(ManaType.class);
        more.putAll(payment.mana());
        more.put(type, spent + 1);
        return Stream.of(new ManaPayment(more, payment.life()));
    }

    /** Returns what is left in a pool after a payment. */
    @Rule("118.3a")
    static Map<ManaType, Integer> left(Map<ManaType, Integer> pool, ManaPayment payment) {
        var left = new EnumMap<ManaType, Integer>(ManaType.class);
        pool.forEach((type, amount) -> {
            var rest = amount - payment.mana().getOrDefault(type, 0);
            if (rest > 0) {
                left.put(type, rest);
            }
        });
        return left;
    }

    /**
     * The mana that a payment can use.
     *
     * @param mana the mana, by type
     * @param asAnyColor the types of mana that can be spent as though it were mana of any color
     */
    private record Pool(Map<ManaType, Integer> mana, Set<ManaType> asAnyColor) {}
}
