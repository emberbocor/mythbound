package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;

/**
 * Spellcasting helpers: {@code mythbound:enchant_cost} (enchanting table costs {@code reduction} levels less, at least 1),
 * {@code mythbound:free_cast} (skills paid from this path's resource cost nothing with {@code chance}) and
 * {@code mythbound:resource_barrier} ({@code fraction} of the damage taken is paid from this path's resource instead,
 * {@code resource_per_damage} for each point, while there is enough).
 */
public interface CastingAbility extends PassiveAbility {
    record EnchantCost(int reduction) implements CastingAbility {
        public static final MapCodec<EnchantCost> CODEC = ExtraCodecs.intRange(1, 30).optionalFieldOf("reduction", 1)
                .xmap(EnchantCost::new, EnchantCost::reduction);

        @Override
        public MapCodec<EnchantCost> codec() {
            return CODEC;
        }

        @Override
        public int enchantCostReduction() {
            return reduction;
        }
    }

    record FreeCast(float chance) implements CastingAbility {
        public static final MapCodec<FreeCast> CODEC = Codec.floatRange(0, 1).fieldOf("chance").xmap(FreeCast::new, FreeCast::chance);

        @Override
        public MapCodec<FreeCast> codec() {
            return CODEC;
        }

        @Override
        public float freeCastChance() {
            return chance;
        }
    }

    record ResourceBarrier(float fraction, float resourcePerDamage) implements CastingAbility {
        public static final MapCodec<ResourceBarrier> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 1).fieldOf("fraction").forGetter(ResourceBarrier::fraction),
                Codec.floatRange(0.01f, 1000).optionalFieldOf("resource_per_damage", 1f).forGetter(ResourceBarrier::resourcePerDamage)
        ).apply(instance, ResourceBarrier::new));

        @Override
        public MapCodec<ResourceBarrier> codec() {
            return CODEC;
        }

        @Override
        public float absorbDamage(AbilityContext context, float amount) {
            float available = AbilityRuntime.resource(context.player(), context.path()) / resourcePerDamage;
            float absorbed = Math.min(amount * fraction, available);
            if (absorbed <= 0) {
                return amount;
            }
            AbilityRuntime.addResource(context.player(), context.path(), -absorbed * resourcePerDamage);
            return amount - absorbed;
        }
    }
}
