package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/**
 * {@code mythbound:night_sight}: the dark looks brighter, at {@code strength} (0-1) of Night Vision. Client side only;
 * off when a renderer mod replaces the vanilla lightmap.
 */
public record NightSightAbility(float strength) implements PassiveAbility {
    public static final MapCodec<NightSightAbility> CODEC = Codec.floatRange(0, 1).fieldOf("strength")
            .xmap(NightSightAbility::new, NightSightAbility::strength);

    @Override
    public MapCodec<NightSightAbility> codec() {
        return CODEC;
    }

    @Override
    public float nightSight() {
        return strength;
    }
}
