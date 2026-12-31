package be.imgn.mtg.engine.play;

import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.query.Board;
import be.imgn.mtg.engine.state.Frame;
import be.imgn.mtg.engine.state.Memory;
import be.imgn.mtg.engine.state.Nature;
import be.imgn.mtg.engine.state.ObjectId;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.oracle.select.Zone;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** What a player can choose as a source of damage. */
@Rule("609.7a")
final class DamageSources {
    private static final Set<Zone> ZONES = Set.of(Zone.BATTLEFIELD, Zone.STACK, Zone.COMMAND);

    private DamageSources() {}

    /** Returns permanents, spells, and what spells, abilities and effects refer to, even if it is gone. */
    static List<ObjectView> of(Board board) {
        var sources = new LinkedHashSet<ObjectId>();
        for (var object : board.objects()) {
            var isAbility = object.object().nature() instanceof Nature.StackAbility;
            if (ZONES.contains(object.object().zone()) && !isAbility) {
                sources.add(object.id());
            }
            if (object.object().zone() == Zone.STACK) {
                for (var mode : object.object().announcement().modes()) {
                    refer(Announcer.frame(object, mode), sources);
                }
            }
        }
        board.state().rules().forEach(rule -> refer(rule.frame(), sources));
        board.state().delayed().forEach(delayed -> refer(delayed.frame(), sources));
        return sources.stream().map(board::known).toList();
    }

    private static void refer(Frame frame, Set<ObjectId> sources) {
        sources.add(frame.source());
        frame.targets().stream().flatMap(List::stream).forEach(target -> add(target, sources));
        frame.memory().get(Memory.FIXED).values().stream()
                .flatMap(List::stream)
                .forEach(subject -> add(subject, sources));
        frame.event().ifPresent(event -> add(event.subject(), sources));
        frame.memory().get(Memory.EARLIER).ifPresent(event -> add(event.subject(), sources));
        sources.addAll(frame.memory().get(Memory.SOURCES));
    }

    private static void add(Object subject, Set<ObjectId> sources) {
        if (subject instanceof ObjectId object) {
            sources.add(object);
        }
    }
}
