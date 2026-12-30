package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Context;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.ability.Ability;
import be.imgn.mtg.oracle.ability.Instructions;
import be.imgn.mtg.oracle.effect.Effect;
import be.imgn.mtg.oracle.mana.ManaType;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Zone;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Which mana permanents could produce, whatever their abilities cost. */
@Rule("106.7")
final class ProducibleMana {
    private final Set<ObjectId> visited = new LinkedHashSet<>();

    private ProducibleMana() {}

    static Set<ManaType> of(ObjectFilter permanents, Context context) {
        return new ProducibleMana().find(permanents, context);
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
        for (var held : permanent.characteristics().abilities()) {
            if (held.ability() instanceof Ability.Activated ability
                    && Timing.isManaAbility(ability)
                    && ability.instructions() instanceof Instructions.Plain plain) {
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
                when context.queries().count(add.amount(), context) > 0 -> types.addAll(add.types());
                case Effect.AddProducibleMana add -> types.addAll(find(add.permanents(), context));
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
