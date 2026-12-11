package io.github.emberbocor.mythbound.core.ability.condition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Conditions on the other entity of the context (victim, attacker or hit entity). */
public final class TargetConditions {
    private TargetConditions() {
    }

    /** {@code target_health_below}: the target's health as a fraction of its max health. */
    public record HealthBelow(float fraction) implements AbilityCondition {
        public static final MapCodec<HealthBelow> CODEC = Codec.floatRange(0, 1).fieldOf("fraction").xmap(HealthBelow::new, HealthBelow::fraction);

        @Override
        public MapCodec<HealthBelow> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.target() instanceof LivingEntity living && living.getHealth() / living.getMaxHealth() < fraction;
        }
    }

    /** {@code target_has_effect}. */
    public record HasEffect(Holder<MobEffect> effect) implements AbilityCondition {
        public static final MapCodec<HasEffect> CODEC = BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").xmap(HasEffect::new, HasEffect::effect);

        @Override
        public MapCodec<HasEffect> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.target() instanceof LivingEntity living && living.hasEffect(effect);
        }
    }

    /** {@code target_is_targeting_player}: the target is a mob whose attack target is the player. */
    public record TargetingPlayer() implements AbilityCondition {
        public static final MapCodec<TargetingPlayer> CODEC = MapCodec.unit(new TargetingPlayer());

        @Override
        public MapCodec<TargetingPlayer> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.target() instanceof Mob mob && mob.getTarget() == context.player();
        }
    }

    /** {@code target_burning}: the target is on fire. */
    public record Burning() implements AbilityCondition {
        public static final MapCodec<Burning> CODEC = MapCodec.unit(new Burning());

        @Override
        public MapCodec<Burning> codec() {
            return CODEC;
        }

        @Override
        public boolean test(AbilityContext context) {
            return context.target() != null && context.target().isOnFire();
        }
    }
}
