package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/**
 * {@code mythbound:lava_swim}: in lava the player accelerates {@code acceleration} times as fast and keeps {@code drag}
 * of their speed every tick (vanilla lava 1 and 0.5; water is about 1 and 0.8). Read on both sides.
 */
public record LavaSwimAbility(float acceleration, double drag) implements PassiveAbility {
    public static final MapCodec<LavaSwimAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 10).optionalFieldOf("acceleration", 1f).forGetter(LavaSwimAbility::acceleration),
            Codec.doubleRange(0, 0.95).optionalFieldOf("drag", 0.8).forGetter(LavaSwimAbility::drag)
    ).apply(instance, LavaSwimAbility::new));

    @Override
    public MapCodec<LavaSwimAbility> codec() {
        return CODEC;
    }
}
