package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ActiveSkill;

/** {@code mythbound:heal}: heals the user; refused at full health. */
public record HealSkill(float amount) implements ActiveSkill {
    public static final MapCodec<HealSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 1000).fieldOf("amount").forGetter(HealSkill::amount)
    ).apply(instance, HealSkill::new));

    @Override
    public MapCodec<HealSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        if (context.player().getHealth() >= context.player().getMaxHealth()) {
            return false;
        }
        context.player().heal(amount);
        return true;
    }
}
