package be.imgn.mtg.engine.query;

import be.imgn.inject.IntoMap;
import be.imgn.inject.Provides;
import be.imgn.mtg.annotations.Rule;
import be.imgn.mtg.engine.state.GameEvent;
import be.imgn.mtg.engine.state.ObjectView;
import be.imgn.mtg.engine.state.PlayerId;
import be.imgn.mtg.engine.support.UnsupportedElementException;
import be.imgn.mtg.oracle.event.DamageKind;
import be.imgn.mtg.oracle.event.DamageRecipients;
import be.imgn.mtg.oracle.event.EventPattern;
import be.imgn.mtg.oracle.event.TurnPart;
import be.imgn.mtg.oracle.select.ObjectFilter;
import be.imgn.mtg.oracle.select.Objects;
import be.imgn.mtg.oracle.select.Place;
import be.imgn.mtg.oracle.select.Selection;
import java.util.Arrays;
import java.util.Optional;

/** Which events each pattern matches. */
final class Patterns {
    private Patterns() {}

    @Provides
    @Rule({"603.6", "603.10", "603.10a"})
    @IntoMap(value = PatternHandler.class, key = "ZoneChange")
    static PatternHandler zoneChange() {
        return PatternHandler.of(
                EventPattern.ZoneChange.class,
                (pattern, event, context) ->
                        event instanceof GameEvent.ZoneChange change && matches(pattern, change, context));
    }

    @Provides
    @Rule({"603.6a", "603.6"})
    @IntoMap(value = PatternHandler.class, key = "Enters")
    static PatternHandler enters() {
        return PatternHandler.of(EventPattern.Enters.class, Patterns::changesZone);
    }

    @Provides
    @Rule({"700.4", "603.10a"})
    @IntoMap(value = PatternHandler.class, key = "Dies")
    static PatternHandler dies() {
        return PatternHandler.of(EventPattern.Dies.class, Patterns::changesZone);
    }

    private static boolean changesZone(EventPattern pattern, GameEvent event, Context context) {
        return event instanceof GameEvent.ZoneChange change
                && ZoneChanges.of(pattern)
                        .filter(named -> matches(named, change, context))
                        .isPresent();
    }

    @Provides
    @Rule("701.6a")
    @IntoMap(value = PatternHandler.class, key = "Countered")
    static PatternHandler countered() {
        return PatternHandler.of(
                EventPattern.Countered.class,
                (pattern, event, context) -> event instanceof GameEvent.Countered countered
                        && context.queries().matches(pattern.objects(), countered.spell(), context));
    }

    @Provides
    @Rule("701.8a")
    @IntoMap(value = PatternHandler.class, key = "Destruction")
    static PatternHandler destruction() {
        return PatternHandler.of(
                EventPattern.Destruction.class,
                (pattern, event, context) -> event instanceof GameEvent.Destruction destruction
                        && context.queries().matches(pattern.objects(), destruction.permanent(), context));
    }

    @Provides
    @Rule({"120.1", "120.9", "603.2c"})
    @IntoMap(value = PatternHandler.class, key = "DealsDamage")
    static PatternHandler dealsDamage() {
        return PatternHandler.of(EventPattern.DealsDamage.class, (pattern, event, context) -> switch (event) {
            case GameEvent.DamageToPermanent damage ->
                isFrom(pattern, damage.source(), damage.combat(), context)
                        && isTo(pattern.recipients(), damage, context);
            case GameEvent.DamageToPlayer damage ->
                isFrom(pattern, damage.source(), damage.combat(), context)
                        && isTo(pattern.recipients(), damage, context);
            case GameEvent.DamageDealt damage ->
                pattern.recipients() == DamageRecipients.Anything.ANYTHING
                        && isFrom(pattern, damage.source(), damage.combat(), context);
            default -> false;
        });
    }

    private static boolean isFrom(
            EventPattern.DealsDamage pattern, ObjectView source, boolean combat, Context context) {
        return isOfKind(pattern.kind(), combat) && context.queries().matches(pattern.sources(), source, context);
    }

    private static boolean isTo(DamageRecipients recipients, GameEvent event, Context context) {
        return switch (recipients) {
            case Objects(var zone, var filter) ->
                event instanceof GameEvent.DamageToPermanent damage
                        && context.queries().isIn(zone, damage.permanent(), context)
                        && context.queries().matches(filter, damage.permanent(), context);
            case DamageRecipients.Players(var players) ->
                event instanceof GameEvent.DamageToPlayer damage && isOneOf(damage.player(), players, context);
            case Selection.Subject subject ->
                switch (event) {
                    case GameEvent.DamageToPermanent damage ->
                        context.queries()
                                .subjects(subject, context)
                                .contains(damage.permanent().id());
                    case GameEvent.DamageToPlayer damage ->
                        context.queries().subjects(subject, context).contains(damage.player());
                    default -> false;
                };
            case DamageRecipients.Either(var parts) -> parts.stream().anyMatch(part -> isTo(part, event, context));
            // All the damage that a source deals at once is another event.
            case DamageRecipients.Anything _ -> false;
        };
    }

    @Provides
    @Rule("603.2b")
    @IntoMap(value = PatternHandler.class, key = "StepBegins")
    static PatternHandler stepBegins() {
        return PatternHandler.of(
                EventPattern.StepBegins.class,
                (pattern, event, context) -> event instanceof GameEvent.TurnPartBegan part
                        && part.part() == pattern.step()
                        && isOneOf(part.player(), pattern.player(), context));
    }

    /** A phase begins when the first of its steps begins, or when it begins itself if it has no steps. */
    @Provides
    @Rule({"500.1", "603.2b"})
    @IntoMap(value = PatternHandler.class, key = "PhaseBegins")
    static PatternHandler phaseBegins() {
        return PatternHandler.of(
                EventPattern.PhaseBegins.class,
                (pattern, event, context) -> event instanceof GameEvent.TurnPartBegan part
                        && Arrays.stream(TurnPart.values())
                                .filter(first -> first.phase() == pattern.phase())
                                .findFirst()
                                .filter(first -> first == part.part())
                                .isPresent()
                        && isOneOf(part.player(), pattern.player(), context));
    }

    @Provides
    @Rule("601.2i")
    @IntoMap(value = PatternHandler.class, key = "SpellCast")
    static PatternHandler spellCast() {
        return PatternHandler.of(
                EventPattern.SpellCast.class,
                (pattern, event, context) -> event instanceof GameEvent.SpellCast cast
                        && isOneOf(cast.spell().controller(), pattern.player(), context)
                        && context.queries().matches(pattern.spells(), cast.spell(), context));
    }

    @Provides
    @Rule("508.3a")
    @IntoMap(value = PatternHandler.class, key = "Attack")
    static PatternHandler attack() {
        return PatternHandler.of(
                EventPattern.Attack.class,
                (pattern, event, context) -> event instanceof GameEvent.Attack attack
                        && context.queries().matches(pattern.attackers(), attack.attacker(), context));
    }

    @Provides
    @Rule("509.3a")
    @IntoMap(value = PatternHandler.class, key = "Block")
    static PatternHandler block() {
        return PatternHandler.of(
                EventPattern.Block.class,
                (pattern, event, context) -> event instanceof GameEvent.Block block
                        && context.queries().matches(pattern.blockers(), block.blocker(), context)
                        && context.queries().matches(pattern.attackers(), block.attacker(), context));
    }

    @Provides
    @Rule("509.3a")
    @IntoMap(value = PatternHandler.class, key = "BecomesBlocking")
    static PatternHandler becomesBlocking() {
        return PatternHandler.of(
                EventPattern.BecomesBlocking.class,
                (pattern, event, context) -> event instanceof GameEvent.BecameBlocking blocking
                        && context.queries().matches(pattern.blockers(), blocking.blocker(), context));
    }

    @Provides
    @Rule("509.3c")
    @IntoMap(value = PatternHandler.class, key = "BecomesBlocked")
    static PatternHandler becomesBlocked() {
        return PatternHandler.of(
                EventPattern.BecomesBlocked.class,
                (pattern, event, context) -> event instanceof GameEvent.BecameBlocked blocked
                        && context.queries().matches(pattern.attackers(), blocked.attacker(), context));
    }

    @Provides
    @Rule("119.9")
    @IntoMap(value = PatternHandler.class, key = "LifeGain")
    static PatternHandler lifeGain() {
        return PatternHandler.of(
                EventPattern.LifeGain.class,
                (pattern, event, context) ->
                        event instanceof GameEvent.LifeGain gain && isOneOf(gain.player(), pattern.player(), context));
    }

    @Provides
    @Rule("119.3")
    @IntoMap(value = PatternHandler.class, key = "LifeLoss")
    static PatternHandler lifeLoss() {
        return PatternHandler.of(
                EventPattern.LifeLoss.class,
                (pattern, event, context) ->
                        event instanceof GameEvent.LifeLoss loss && isOneOf(loss.player(), pattern.player(), context));
    }

    @Provides
    @Rule("121.1")
    @IntoMap(value = PatternHandler.class, key = "CardDraw")
    static PatternHandler cardDraw() {
        return PatternHandler.of(
                EventPattern.CardDraw.class,
                (pattern, event, context) ->
                        event instanceof GameEvent.CardDraw draw && isOneOf(draw.player(), pattern.player(), context));
    }

    @Provides
    @Rule({"603.2e", "701.26b"})
    @IntoMap(value = PatternHandler.class, key = "BecomesUntapped")
    static PatternHandler becomesUntapped() {
        return PatternHandler.of(
                EventPattern.BecomesUntapped.class,
                (pattern, event, context) -> event instanceof GameEvent.BecameUntapped untapped
                        && context.queries().matches(pattern.objects(), untapped.permanent(), context));
    }

    @Provides
    @Rule("603.2e")
    @IntoMap(value = PatternHandler.class, key = "BecomesTapped")
    static PatternHandler becomesTapped() {
        return PatternHandler.of(
                EventPattern.BecomesTapped.class,
                (pattern, event, context) -> event instanceof GameEvent.BecameTapped tapped
                        && context.queries().matches(pattern.objects(), tapped.permanent(), context));
    }

    @Provides
    @Rule("701.9a")
    @IntoMap(value = PatternHandler.class, key = "Discard")
    static PatternHandler discard() {
        return PatternHandler.of(
                EventPattern.Discard.class,
                (pattern, event, context) -> event instanceof GameEvent.Discard discard
                        && context.queries()
                                .players(pattern.player(), context)
                                .contains(discard.card().object().owner())
                        && context.queries().matches(pattern.cards(), discard.card(), context));
    }

    @Provides
    @Rule("603.2")
    @IntoMap(value = PatternHandler.class, key = "AnyOf")
    static PatternHandler anyOf() {
        return PatternHandler.of(
                EventPattern.AnyOf.class,
                (pattern, event, context) -> pattern.patterns().stream()
                        .anyMatch(part -> context.queries().matches(part, event, context)));
    }

    @Provides
    @Rule({"109.2", "115.1"})
    @IntoMap(value = PatternHandler.class, key = "BecomesTarget")
    static PatternHandler becomesTarget() {
        return PatternHandler.of(
                EventPattern.BecomesTarget.class,
                (pattern, event, context) -> event instanceof GameEvent.BecameTarget became
                        && became.object().object().isPermanent()
                        && context.queries().matches(pattern.objects(), became.object(), context));
    }

    /** A state is not an event: abilities look for it whenever anything changes. */
    @Provides
    @Rule("603.8")
    @IntoMap(value = PatternHandler.class, key = "StateHolds")
    static PatternHandler stateHolds() {
        return PatternHandler.of(EventPattern.StateHolds.class, (pattern, event, context) -> false);
    }

    private static boolean isOneOf(PlayerId player, Selection.OfPlayers players, Context context) {
        return context.queries().players(players, context).contains(player);
    }

    private static boolean isOfKind(DamageKind kind, boolean combat) {
        return switch (kind) {
            case ANY -> true;
            case COMBAT -> combat;
            case NONCOMBAT -> !combat;
        };
    }

    /**
     * Matches a new token, which comes from no zone, only if the origin does not matter, and a permanent that leaves
     * the game only if the destination does not matter.
     */
    @Rule({"111.2", "603.6c"})
    private static boolean matches(EventPattern.ZoneChange pattern, GameEvent.ZoneChange change, Context context) {
        var before = change.before();
        var after = change.after();
        var object = context.queries().looksBack(pattern, change) ? before.or(() -> after) : after.or(() -> before);
        return isIn(pattern.from(), before, context)
                && isIn(pattern.to(), after, context)
                && context.queries().matches(pattern.objects(), object.orElseThrow(), context);
    }

    private static boolean isIn(Place place, Optional<ObjectView> object, Context context) {
        return object.map(existing -> context.queries().isIn(place, existing, context))
                .orElse(place == Place.Anywhere.ANYWHERE);
    }

    @Provides
    @Rule({"120.1", "603.2c"})
    @IntoMap(value = PatternHandler.class, key = "IsDealtDamage")
    static PatternHandler isDealtDamage() {
        return PatternHandler.of(
                EventPattern.IsDealtDamage.class,
                (pattern, event, context) -> isDealtTo(pattern.recipients(), event, context));
    }

    /** All the damage that a permanent or a player is dealt at once is one event. */
    @Rule({"120.1", "603.2c"})
    private static boolean isDealtTo(DamageRecipients recipients, GameEvent event, Context context) {
        return switch (recipients) {
            case Objects(var zone, var filter) ->
                event instanceof GameEvent.DamageTaken damage
                        && context.queries().isIn(zone, damage.permanent(), context)
                        && context.queries().matches(filter, damage.permanent(), context);
            case DamageRecipients.Players(var players) ->
                event instanceof GameEvent.DamageTakenByPlayer damage && isOneOf(damage.player(), players, context);
            case DamageRecipients.Either(var parts) -> parts.stream().anyMatch(part -> isDealtTo(part, event, context));
            case Selection.Subject _, DamageRecipients.Anything _ -> throw new UnsupportedElementException(recipients);
        };
    }

    @Provides
    @Rule("603.2")
    @IntoMap(value = PatternHandler.class, key = "CausedBy")
    static PatternHandler causedBy() {
        return PatternHandler.of(EventPattern.CausedBy.class, (pattern, event, context) -> {
            var isCause = switch (pattern.cause()) {
                case ObjectFilter.Any _ -> event.cause().isPresent();
                case ObjectFilter.ControlledBy(var controllers) ->
                    event.cause()
                            .filter(context.queries().players(controllers, context)::contains)
                            .isPresent();
                default -> throw new UnsupportedElementException(pattern);
            };
            return isCause && context.queries().matches(pattern.event(), event, context);
        });
    }

    /** A library of no cards or of one card is shuffled too. */
    @Provides
    @Rule({"701.24a", "701.24e"})
    @IntoMap(value = PatternHandler.class, key = "Shuffle")
    static PatternHandler shuffle() {
        return PatternHandler.of(
                EventPattern.Shuffle.class,
                (pattern, event, context) -> event instanceof GameEvent.Shuffle shuffle
                        && context.queries().players(pattern.player(), context).contains(shuffle.player()));
    }

    @Provides
    @Rule({"106.12", "106.12a"})
    @IntoMap(value = PatternHandler.class, key = "TappedForMana")
    static PatternHandler tappedForMana() {
        return PatternHandler.of(
                EventPattern.TappedForMana.class,
                (pattern, event, context) -> event instanceof GameEvent.TappedForMana tapped
                        && context.queries().players(pattern.players(), context).contains(tapped.player())
                        && context.queries().matches(pattern.permanents(), tapped.permanent(), context));
    }

    @Provides
    @Rule({"120.3a", "120.4c"})
    @IntoMap(value = PatternHandler.class, key = "DamageLowersLife")
    static PatternHandler damageLowersLife() {
        return PatternHandler.of(
                EventPattern.DamageLowersLife.class,
                (pattern, event, context) -> event instanceof GameEvent.LifeLoss loss
                        && loss.fromDamage()
                        && loss.left() < context.queries().count(pattern.below(), context)
                        && context.queries().players(pattern.players(), context).contains(loss.player()));
    }

    /** Matches a coin that would be flipped, and one that was. */
    @Provides
    @Rule({"614.1", "705.1"})
    @IntoMap(value = PatternHandler.class, key = "CoinFlip")
    static PatternHandler coinFlip() {
        return PatternHandler.of(EventPattern.CoinFlip.class, (pattern, event, context) -> switch (event) {
            case GameEvent.CoinToss toss -> isOneOf(toss.player(), pattern.player(), context);
            case GameEvent.CoinFlip flip -> isOneOf(flip.player(), pattern.player(), context);
            default -> false;
        });
    }
}
