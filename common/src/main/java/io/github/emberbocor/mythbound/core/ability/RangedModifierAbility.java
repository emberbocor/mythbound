package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:ranged_modifier}: bows and crossbows take {@code draw_time} times as long to draw (1.3 = 30% slower). */
public record RangedModifierAbility(float drawTime) implements PassiveAbility {
    public static final MapCodec<RangedModifierAbility> CODEC = Codec.floatRange(0.1f, 10).fieldOf("draw_time")
            .xmap(RangedModifierAbility::new, RangedModifierAbility::drawTime);

    @Override
    public MapCodec<RangedModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public double drawTimeMultiplier() {
        return drawTime;
    }
}
