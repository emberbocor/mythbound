package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PathType;

/** {@code mythbound:xp_multiplier}: multiplies character XP gained on the given path. */
public record XpMultiplierAbility(PathScope path, double multiplier) implements PassiveAbility {
    public static final MapCodec<XpMultiplierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PathScope.CODEC.optionalFieldOf("path", PathScope.BOTH).forGetter(XpMultiplierAbility::path),
            Codec.doubleRange(0, 100).fieldOf("multiplier").forGetter(XpMultiplierAbility::multiplier)
    ).apply(instance, XpMultiplierAbility::new));

    @Override
    public MapCodec<XpMultiplierAbility> codec() {
        return CODEC;
    }

    @Override
    public double xpMultiplier(PathType type) {
        return path.includes(type) ? multiplier : 1.0;
    }
}
