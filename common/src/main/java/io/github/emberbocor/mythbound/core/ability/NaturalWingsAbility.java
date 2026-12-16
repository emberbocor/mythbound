package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:natural_wings} grants free gliding independently of any launch or thrust. */
public record NaturalWingsAbility() implements PassiveAbility {
    public static final MapCodec<NaturalWingsAbility> CODEC = MapCodec.unit(new NaturalWingsAbility());

    @Override
    public MapCodec<NaturalWingsAbility> codec() {
        return CODEC;
    }
}
