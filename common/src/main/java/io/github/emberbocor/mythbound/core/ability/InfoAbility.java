package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:info}: no effect of its own; only its description is shown (a trait carried by other data). */
public record InfoAbility() implements PassiveAbility {
    public static final MapCodec<InfoAbility> CODEC = MapCodec.unit(new InfoAbility());

    @Override
    public MapCodec<InfoAbility> codec() {
        return CODEC;
    }
}
