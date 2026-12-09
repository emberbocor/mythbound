package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * {@code mythbound:fall_damage_modifier}: falls up to {@code safe_distance} more blocks deal no damage, and fall damage
 * is multiplied by {@code multiplier} (through the vanilla safe fall distance and fall damage multiplier attributes).
 */
public record FallDamageModifierAbility(double safeDistance, double multiplier) implements PassiveAbility {
    public static final MapCodec<FallDamageModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 1024).optionalFieldOf("safe_distance", 0.0).forGetter(FallDamageModifierAbility::safeDistance),
            Codec.doubleRange(0, 10).optionalFieldOf("multiplier", 1.0).forGetter(FallDamageModifierAbility::multiplier)
    ).apply(instance, FallDamageModifierAbility::new));

    @Override
    public MapCodec<FallDamageModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public void collect(PassiveContext context) {
        if (safeDistance != 0) {
            context.attribute(Attributes.SAFE_FALL_DISTANCE, safeDistance, AttributeModifier.Operation.ADD_VALUE);
        }
        if (multiplier != 1) {
            context.attribute(Attributes.FALL_DAMAGE_MULTIPLIER, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
    }
}
