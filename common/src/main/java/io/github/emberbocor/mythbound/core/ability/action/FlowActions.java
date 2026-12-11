package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.TargetFilter;
import io.github.emberbocor.mythbound.core.ability.runtime.Delays;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Actions that run other actions: {@code chain}, {@code area}, {@code delayed} and {@code conditional}. */
public final class FlowActions {
    private FlowActions() {
    }

    /**
     * Jumps from the target to up to {@code count} more entities, each the nearest one within {@code range} of the last
     * that matches {@code targets} and was not hit yet, running {@code actions} on each; {@code particles} draw the jumps.
     */
    public record Chain(int count, double range, TargetFilter targets, List<AbilityAction> actions, List<ParticleSpec> particles) implements AbilityAction {
        public static final MapCodec<Chain> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.intRange(1, 16).fieldOf("count").forGetter(Chain::count),
                Codec.doubleRange(1, 16).optionalFieldOf("range", 5.0).forGetter(Chain::range),
                TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(Chain::targets),
                AbilityActions.LIST.fieldOf("actions").forGetter(Chain::actions),
                ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(Chain::particles)
        ).apply(instance, Chain::new));

        @Override
        public MapCodec<Chain> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            if (!(context.target() instanceof LivingEntity first)) {
                return;
            }
            List<Entity> hit = new ArrayList<>(List.of(first, context.player()));
            LivingEntity last = first;
            for (int i = 0; i < count; i++) {
                LivingEntity from = last;
                LivingEntity next = targets.around(context.player(), from.position(), range).stream()
                        .filter(entity -> !hit.contains(entity)).min(Comparator.comparingDouble(entity -> entity.distanceToSqr(from))).orElse(null);
                if (next == null) {
                    return;
                }
                Fx.line(context.level(), particles, from.position().add(0, from.getBbHeight() / 2, 0), next.position().add(0, next.getBbHeight() / 2, 0), 0.3);
                AbilityActions.runAll(actions, context.withTarget(next));
                hit.add(next);
                last = next;
            }
        }
    }

    /** {@code actions} on every entity within {@code radius} of the target (or the player) that matches {@code targets}. */
    public record Area(double radius, TargetFilter targets, List<AbilityAction> actions, ActionTarget at) implements AbilityAction {
        public static final MapCodec<Area> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0.5, 32).fieldOf("radius").forGetter(Area::radius),
                TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(Area::targets),
                AbilityActions.LIST.fieldOf("actions").forGetter(Area::actions),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.TARGET).forGetter(Area::at)
        ).apply(instance, Area::new));

        @Override
        public MapCodec<Area> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity center = at.entity(context);
            if (center == null) {
                return;
            }
            for (LivingEntity target : targets.around(context.player(), center.position(), radius)) {
                if (target != center) {
                    AbilityActions.runAll(actions, context.withTarget(target));
                }
            }
        }
    }

    /** {@code actions} after {@code ticks}, on the same target if it is still alive (and the player still online). */
    public record Delayed(int ticks, List<AbilityAction> actions) implements AbilityAction {
        public static final MapCodec<Delayed> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.intRange(1, 6000).fieldOf("ticks").forGetter(Delayed::ticks),
                AbilityActions.LIST.fieldOf("actions").forGetter(Delayed::actions)
        ).apply(instance, Delayed::new));

        @Override
        public MapCodec<Delayed> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Delays.schedule(context, ticks, actions);
        }
    }

    /** {@code actions} when {@code condition} holds, otherwise {@code else}. */
    public record Conditional(AbilityCondition condition, List<AbilityAction> actions, List<AbilityAction> otherwise) implements AbilityAction {
        public static final MapCodec<Conditional> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                AbilityConditions.CODEC.fieldOf("condition").forGetter(Conditional::condition),
                AbilityActions.LIST.fieldOf("actions").forGetter(Conditional::actions),
                AbilityActions.LIST.optionalFieldOf("else", List.of()).forGetter(Conditional::otherwise)
        ).apply(instance, Conditional::new));

        @Override
        public MapCodec<Conditional> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            AbilityActions.runAll(condition.test(context) ? actions : otherwise, context);
        }
    }
}
