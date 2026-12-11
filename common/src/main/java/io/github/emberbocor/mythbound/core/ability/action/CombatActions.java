package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.ability.runtime.Marks;
import io.github.emberbocor.mythbound.core.ability.runtime.MobControl;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.ability.TargetFilter;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import io.github.emberbocor.mythbound.core.registry.MythboundDamageTypes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** {@code damage}, {@code knockback}, {@code stun} and {@code timed_damage_modifier}. */
public final class CombatActions {
    private CombatActions() {
    }

    /**
     * Skill damage caused by the player: {@code amount}, plus {@code attack_damage_multiplier} times the player's attack
     * damage, plus {@code mark_fraction} of the damage the target took while marked; {@code damage_type} defaults to a
     * player attack.
     */
    public record Damage(float amount, Optional<ResourceKey<DamageType>> damageType, ActionTarget target, float attackDamageMultiplier,
                         float markFraction) implements AbilityAction {
        public static final MapCodec<Damage> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 10000).optionalFieldOf("amount", 0f).forGetter(Damage::amount),
                ResourceKey.codec(Registries.DAMAGE_TYPE).optionalFieldOf("damage_type").forGetter(Damage::damageType),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.TARGET).forGetter(Damage::target),
                Codec.floatRange(0, 100).optionalFieldOf("attack_damage_multiplier", 0f).forGetter(Damage::attackDamageMultiplier),
                Codec.floatRange(0, 100).optionalFieldOf("mark_fraction", 0f).forGetter(Damage::markFraction)
        ).apply(instance, Damage::new));

        @Override
        public MapCodec<Damage> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity == null) {
                return;
            }
            float total = amount + attackDamageMultiplier * (float) context.player().getAttributeValue(Attributes.ATTACK_DAMAGE)
                    + (markFraction > 0 ? markFraction * Marks.take(entity) : 0);
            if (total > 0) {
                hurt(context, entity, damageType, total);
            }
        }

        /** Hurts {@code entity} by the player as skill damage. */
        public static void hurt(AbilityContext context, LivingEntity entity, Optional<ResourceKey<DamageType>> damageType, float amount) {
            DamageSource source = damageType.flatMap(key -> context.level().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).get(key))
                    .map(holder -> new DamageSource((Holder<DamageType>) holder, context.player()))
                    .orElseGet(() -> context.player().damageSources().playerAttack(context.player()));
            AbilityRuntime.skillDamage(() -> entity.hurtServer(context.level(), source, amount));
        }
    }

    /** Pushes the target away from the player ({@code strength} below 0 pulls it closer). */
    public record Knockback(double strength, double lift, ActionTarget target) implements AbilityAction {
        public static final MapCodec<Knockback> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(-10, 10).fieldOf("strength").forGetter(Knockback::strength),
                Codec.doubleRange(0, 5).optionalFieldOf("lift", 0.2).forGetter(Knockback::lift),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.TARGET).forGetter(Knockback::target)
        ).apply(instance, Knockback::new));

        @Override
        public MapCodec<Knockback> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity == null || entity == context.player()) {
                return;
            }
            Vec3 away = entity.position().subtract(context.player().position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 1.0E-4 ? context.player().getLookAngle().multiply(1, 0, 1) : away;
            Vec3 push = away.normalize().scale(strength * (1.0 - entity.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)));
            entity.setDeltaMovement(entity.getDeltaMovement().add(push.x, lift, push.z));
            entity.hurtMarked = true;
        }
    }

    /** The target cannot move or attack for {@code duration} ticks (Slowness X, target cleared, its damage cancelled). */
    public record Stun(int duration, ActionTarget target) implements AbilityAction {
        public static final MapCodec<Stun> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(Stun::duration),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.TARGET).forGetter(Stun::target)
        ).apply(instance, Stun::new));

        @Override
        public MapCodec<Stun> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null && entity != context.player()) {
                MobControl.stun(entity, duration, context.player());
            }
        }
    }

    /** Multiplies the damage the player deals ({@code outgoing}) or takes ({@code incoming}) for {@code duration} ticks. */
    public record TimedModifier(Direction direction, float multiplier, int duration) implements AbilityAction {
        public static final MapCodec<TimedModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Direction.CODEC.fieldOf("direction").forGetter(TimedModifier::direction),
                Codec.floatRange(0, 100).fieldOf("multiplier").forGetter(TimedModifier::multiplier),
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(TimedModifier::duration)
        ).apply(instance, TimedModifier::new));

        @Override
        public MapCodec<TimedModifier> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            AbilityRuntime.addTimedModifier(context.player(), direction == Direction.INCOMING, multiplier, duration);
        }
    }

    public enum Direction implements StringRepresentable {
        INCOMING, OUTGOING;

        public static final Codec<Direction> CODEC = StringRepresentable.fromEnum(Direction::values);

        @Override
        public String getSerializedName() {
            return this == INCOMING ? "incoming" : "outgoing";
        }
    }

    /**
     * A fan-shaped shockwave behind the target, away from the player: entities within {@code range} of the target and
     * within {@code angle} degrees of that direction that match {@code targets} take {@code fraction} of the damage in
     * the context (the hit that caused it) as skill damage; {@code particles} draw the fan.
     */
    public record ShockwaveBehind(double range, double angle, float fraction, TargetFilter targets, List<ParticleSpec> particles) implements AbilityAction {
        public static final MapCodec<ShockwaveBehind> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0.5, 16).optionalFieldOf("range", 3.0).forGetter(ShockwaveBehind::range),
                Codec.doubleRange(1, 360).optionalFieldOf("angle", 90.0).forGetter(ShockwaveBehind::angle),
                Codec.floatRange(0, 10).optionalFieldOf("fraction", 0.4f).forGetter(ShockwaveBehind::fraction),
                TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(ShockwaveBehind::targets),
                ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(ShockwaveBehind::particles)
        ).apply(instance, ShockwaveBehind::new));

        @Override
        public MapCodec<ShockwaveBehind> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            if (!(context.target() instanceof LivingEntity victim) || context.amount() <= 0) {
                return;
            }
            Vec3 direction = victim.position().subtract(context.player().position()).multiply(1, 0, 1);
            if (direction.lengthSqr() < 1.0E-4) {
                return;
            }
            Vec3 forward = direction.normalize();
            double cos = Math.cos(Math.toRadians(angle / 2));
            float damage = context.amount() * fraction;
            ServerLevel level = context.level();
            for (int i = 1; i <= 3; i++) {
                Vec3 at = victim.position().add(forward.scale(range * i / 3)).add(0, victim.getBbHeight() / 2, 0);
                Fx.particles(level, particles, at.x, at.y, at.z);
            }
            DamageSource source = new DamageSource(MythboundDamageTypes.holder(level, MythboundDamageTypes.SKILL), context.player());
            for (LivingEntity other : targets.around(context.player(), victim.position(), range)) {
                Vec3 to = other.position().subtract(victim.position()).multiply(1, 0, 1);
                if (other != victim && other != context.player() && to.lengthSqr() > 1.0E-4 && to.normalize().dot(forward) >= cos) {
                    AbilityRuntime.skillDamage(() -> other.hurtServer(level, source, damage));
                }
            }
        }
    }
}
