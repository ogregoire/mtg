package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.mana.ProducedMana;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Zone;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Which mana permanents could produce, whatever their abilities cost. */
@Rule("106.7")
final class ProducibleMana {
    private static final List<ManaType> COLORS =
            List.of(ManaType.WHITE, ManaType.BLUE, ManaType.BLACK, ManaType.RED, ManaType.GREEN);

    private final Set<ObjectId> visited = new LinkedHashSet<>();

    private ProducibleMana() {}

    static Set<ManaType> of(ObjectFilter permanents, Context context) {
        return new ProducibleMana().find(permanents, context);
    }

    /** Returns the types of mana that can be added. Colorless is not a color. */
    @Rule({"106.1a", "106.5", "106.7"})
    static Collection<ManaType> types(ProducedMana mana, Context context) {
        return switch (mana) {
            case ProducedMana.Symbols symbols -> symbols.symbols();
            case ProducedMana.OneOf one ->
                one.options().stream()
                        .flatMap(option -> option.symbols().stream())
                        .toList();
            case ProducedMana.AnyOneColor _ -> COLORS;
            case ProducedMana.AnyCombination combination ->
                switch (combination.of()) {
                    case ProducedMana.AnyColor _ -> COLORS;
                    case ProducedMana.Symbols symbols -> symbols.symbols();
                };
            case ProducedMana.AnyColorProducibleBy by ->
                of(by.permanents(), context).stream()
                        .filter(type -> type != ManaType.COLORLESS)
                        .toList();
            case ProducedMana.ForEach each -> types(each.mana(), context);
            case ProducedMana.AmountOf amountOf -> amountOf.mana().symbols();
            case ProducedMana.AnyTypeProducedBy by -> producedWhenTapped(by, context);
            case ProducedMana.OfColor _, ProducedMana.DifferentColors _, ProducedMana.AnyTypeProducibleBy _ ->
                throw new UnsupportedElementException(mana);
        };
    }

    /**
     * Returns the types of mana that the permanent of the event produced when it was tapped for mana. Only that
     * permanent is known to have produced mana.
     */
    @Rule({"106.1b", "106.12a"})
    private static Collection<ManaType> producedWhenTapped(ProducedMana.AnyTypeProducedBy mana, Context context) {
        return context.frame()
                .event()
                .filter(GameEvent.TappedForMana.class::isInstance)
                .map(GameEvent.TappedForMana.class::cast)
                .filter(tapped -> context.queries()
                        .subjects(mana.permanent(), context)
                        .equals(List.of(tapped.permanent().id())))
                .orElseThrow(() -> new UnsupportedElementException(mana))
                .mana();
    }

    /** Mana of which the amount is zero is not produced. */
    private static boolean isSome(ProducedMana mana, Context context) {
        var queries = context.queries();
        return switch (mana) {
            case ProducedMana.Symbols _, ProducedMana.OneOf _ -> true;
            case ProducedMana.AnyOneColor any -> queries.count(any.amount(), context) > 0;
            case ProducedMana.AnyCombination combination -> queries.count(combination.amount(), context) > 0;
            case ProducedMana.AnyColorProducibleBy by -> queries.count(by.amount(), context) > 0;
            case ProducedMana.ForEach each -> queries.count(each.count(), context) > 0 && isSome(each.mana(), context);
            case ProducedMana.AmountOf amountOf -> queries.count(amountOf.amount(), context) > 0;
            case ProducedMana.AnyTypeProducedBy by -> queries.count(by.amount(), context) > 0;
            case ProducedMana.OfColor _, ProducedMana.DifferentColors _, ProducedMana.AnyTypeProducibleBy _ ->
                throw new UnsupportedElementException(mana);
        };
    }

    /** Skips permanents that were asked before, because nothing can be defined by itself. */
    private Set<ManaType> find(ObjectFilter permanents, Context context) {
        var types = new LinkedHashSet<ManaType>();
        for (var permanent : context.queries().all(new Objects(Zone.BATTLEFIELD, permanents), context)) {
            if (visited.add(permanent.id())) {
                types.addAll(producedBy(permanent, context));
            }
        }
        return types;
    }

    private Set<ManaType> producedBy(ObjectView permanent, Context context) {
        var types = new LinkedHashSet<ManaType>();
        var own = context.queries().context(context.board(), Frame.of(permanent));
        for (var ability :
                permanent.characteristics().abilitiesOf(Ability.Activated.class).toList()) {
            if (Timing.isManaAbility(ability) && ability.instructions() instanceof Instructions.Plain plain) {
                types.addAll(added(plain.effects(), own));
            }
        }
        return types;
    }

    private Set<ManaType> added(List<Effect> effects, Context context) {
        var types = new LinkedHashSet<ManaType>();
        for (var effect : effects) {
            switch (effect) {
                case Effect.AddMana add
                when isSome(add.mana(), context) ->
                    types.addAll(
                            add.mana() instanceof ProducedMana.AnyColorProducibleBy by
                                    ? find(by.permanents(), context)
                                    : types(add.mana(), context));
                case Effect.If branch ->
                    types.addAll(added(
                            context.queries().holds(branch.condition(), context) ? branch.then() : branch.otherwise(),
                            context));
                default -> types.addAll(added(Timing.parts(effect), context));
            }
        }
        return types;
    }
}
