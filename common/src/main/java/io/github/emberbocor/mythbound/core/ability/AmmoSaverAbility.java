package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:ammo_saver}: a shot arrow is given back with {@code chance}; the shot arrow then cannot be picked up. */
public record AmmoSaverAbility(float chance) implements PassiveAbility {
    public static final MapCodec<AmmoSaverAbility> CODEC = Codec.floatRange(0, 1).fieldOf("chance").xmap(AmmoSaverAbility::new, AmmoSaverAbility::chance);

    @Override
    public MapCodec<AmmoSaverAbility> codec() {
        return CODEC;
    }

    @Override
    public float ammoSaveChance() {
        return chance;
    }
}
