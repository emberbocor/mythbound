package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/** {@code apply_effect}, {@code remove_effect} and {@code heal}. */
public final class EffectActions {
    private EffectActions() {
    }

    public record Apply(Holder<MobEffect> effect, int duration, int amplifier, ActionTarget target, boolean showIcon) implements AbilityAction {
        public static final MapCodec<Apply> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(Apply::effect),
                ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(Apply::duration),
                ExtraCodecs.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(Apply::amplifier),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.SELF).forGetter(Apply::target),
                Codec.BOOL.optionalFieldOf("show_icon", true).forGetter(Apply::showIcon)
        ).apply(instance, Apply::new));

        @Override
        public MapCodec<Apply> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null) {
                entity.addEffect(new MobEffectInstance(effect, duration, amplifier, false, true, showIcon), context.player());
            }
        }
    }

    public record Remove(Holder<MobEffect> effect, ActionTarget target) implements AbilityAction {
        public static final MapCodec<Remove> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(Remove::effect),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.SELF).forGetter(Remove::target)
        ).apply(instance, Remove::new));

        @Override
        public MapCodec<Remove> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null) {
                entity.removeEffect(effect);
            }
        }
    }

    /** Heals {@code amount} plus {@code fraction} of max health plus {@code damage_fraction} of the damage in the context (lifesteal on a hit). */
    public record Heal(float amount, float fraction, ActionTarget target, float damageFraction) implements AbilityAction {
        public static final MapCodec<Heal> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 1000).optionalFieldOf("amount", 0f).forGetter(Heal::amount),
                Codec.floatRange(0, 1).optionalFieldOf("fraction", 0f).forGetter(Heal::fraction),
                ActionTarget.CODEC.optionalFieldOf("target", ActionTarget.SELF).forGetter(Heal::target),
                Codec.floatRange(0, 10).optionalFieldOf("damage_fraction", 0f).forGetter(Heal::damageFraction)
        ).apply(instance, Heal::new));

        @Override
        public MapCodec<Heal> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            LivingEntity entity = target.living(context);
            if (entity != null) {
                entity.heal(amount + fraction * entity.getMaxHealth() + damageFraction * context.amount());
            }
        }
    }
}
