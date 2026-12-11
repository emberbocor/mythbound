package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.TargetFilter;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.registry.MythboundDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** {@code grow_plants}, {@code ignite}, {@code launch}, {@code explode} and {@code timed_attribute_modifier}. */
public final class WorldActions {
    private WorldActions() {
    }

    /** Bone meal on plants within {@code radius} blocks (a square) around the target's feet. */
    public record GrowPlants(int radius, ActionTarget at) implements AbilityAction {
        public static final MapCodec<GrowPlants> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.intRange(0, 8).optionalFieldOf("radius", 1).forGetter(GrowPlants::radius),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.SELF).forGetter(GrowPlants::at)
        ).apply(instance, GrowPlants::new));

        @Override
        public MapCodec<GrowPlants> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity entity = at.entity(context);
            if (entity == null) {
                return;
            }
            ServerLevel level = context.level();
            BlockPos center = entity.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -1, -radius), center.offset(radius, 1, radius))) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof BonemealableBlock plant && plant.isValidBonemealTarget(level, pos, state)) {
                    if (plant.isBonemealSuccess(level, level.getRandom(), pos, state)) {
                        plant.performBonemeal(level, level.getRandom(), pos.immutable(), state);
                    }
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
                }
            }
        }
    }

    /** Sets the target on fire for {@code seconds}. */
    public record Ignite(float seconds, ActionTarget target) implements AbilityAction {
        public static final MapCodec<Ignite> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 600).fieldOf("seconds").forGetter(Ignite::seconds),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.TARGET).forGetter(Ignite::target)
        ).apply(instance, Ignite::new));

        @Override
        public MapCodec<Ignite> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null) {
                entity.setRemainingFireTicks(Math.max(entity.getRemainingFireTicks(), Math.round(seconds * 20)));
            }
        }
    }

    /** Throws the target up by {@code strength} (less with knockback resistance). */
    public record Launch(double strength, ActionTarget target) implements AbilityAction {
        public static final MapCodec<Launch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0, 5).fieldOf("strength").forGetter(Launch::strength),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.TARGET).forGetter(Launch::target)
        ).apply(instance, Launch::new));

        @Override
        public MapCodec<Launch> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null) {
                double up = strength * (1.0 - entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                entity.setDeltaMovement(entity.getDeltaMovement().add(0, up, 0));
                entity.hurtMarked = true;
            }
        }
    }

    /**
     * An explosion at the target that never breaks blocks: {@code damage} skill damage (less further from the centre) and
     * {@code knockback} to every entity within {@code radius} matching {@code targets}.
     */
    public record Explode(double radius, float damage, double knockback, TargetFilter targets, ActionTarget at) implements AbilityAction {
        public static final MapCodec<Explode> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.doubleRange(0.5, 16).fieldOf("radius").forGetter(Explode::radius),
                Codec.floatRange(0, 1000).optionalFieldOf("damage", 0f).forGetter(Explode::damage),
                Codec.doubleRange(0, 5).optionalFieldOf("knockback", 0.5).forGetter(Explode::knockback),
                TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(Explode::targets),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.TARGET).forGetter(Explode::at)
        ).apply(instance, Explode::new));

        @Override
        public MapCodec<Explode> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity center = at.entity(context);
            Vec3 pos = center == null ? context.player().position() : center.position();
            ServerLevel level = context.level();
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.x, pos.y + 0.5, pos.z, 1, 0, 0, 0, 0);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 1.0F);
            DamageSource source = new DamageSource(MythboundDamageTypes.holder(level, MythboundDamageTypes.SKILL), context.player());
            for (LivingEntity target : targets.around(context.player(), pos, radius)) {
                if (target == center) {
                    continue;
                }
                double falloff = 1 - target.position().distanceTo(pos) / (radius + 1);
                if (damage > 0) {
                    AbilityRuntime.skillDamage(() -> target.hurtServer(level, source, (float) (damage * falloff)));
                }
                Vec3 away = target.position().subtract(pos).multiply(1, 0, 1);
                away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize();
                double push = knockback * falloff * (1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                target.setDeltaMovement(target.getDeltaMovement().add(away.x * push, 0.3 * push, away.z * push));
                target.hurtMarked = true;
            }
        }
    }

    /** A modifier on one of the player's attributes for {@code duration} ticks; using it again restarts it. */
    public record TimedAttribute(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation, int duration) implements AbilityAction {
        public static final MapCodec<TimedAttribute> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(TimedAttribute::attribute),
                Codec.DOUBLE.fieldOf("amount").forGetter(TimedAttribute::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE).forGetter(TimedAttribute::operation),
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(TimedAttribute::duration)
        ).apply(instance, TimedAttribute::new));

        @Override
        public MapCodec<TimedAttribute> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            String id = "timed/" + context.path().getSerializedName() + "/" + attribute.unwrapKey().map(key -> key.identifier().getPath()).orElse("attribute")
                    + "/" + operation.getSerializedName();
            AbilityRuntime.addTimedAttribute(context.player(), attribute, new AttributeModifier(Mythbound.id(id), amount, operation), duration);
        }
    }
}
