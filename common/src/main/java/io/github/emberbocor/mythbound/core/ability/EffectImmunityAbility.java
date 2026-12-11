package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;

/** {@code mythbound:effect_immunity}: the listed mob effects never apply to the player. */
public record EffectImmunityAbility(IdOrTagList<MobEffect> effects) implements PassiveAbility {
    public static final MapCodec<EffectImmunityAbility> CODEC = IdOrTagList.codec(Registries.MOB_EFFECT).fieldOf("effects")
            .xmap(EffectImmunityAbility::new, EffectImmunityAbility::effects);

    @Override
    public MapCodec<EffectImmunityAbility> codec() {
        return CODEC;
    }

    @Override
    public boolean blocksEffect(Holder<MobEffect> effect) {
        return effects.matchesAny(effect);
    }
}
