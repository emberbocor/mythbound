package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;

/** {@code mythbound:effect}: a mob effect kept on the player while active (and while {@code condition} holds). */
public record EffectAbility(Holder<MobEffect> effect, int amplifier, boolean showIcon, Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<EffectAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(EffectAbility::effect),
            ExtraCodecs.intRange(0, 255).optionalFieldOf("amplifier", 0).forGetter(EffectAbility::amplifier),
            Codec.BOOL.optionalFieldOf("show_icon", true).forGetter(EffectAbility::showIcon),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(EffectAbility::condition)
    ).apply(instance, EffectAbility::new));

    @Override
    public MapCodec<EffectAbility> codec() {
        return CODEC;
    }

    @Override
    public void collect(PassiveContext context) {
        context.effect(effect, amplifier, showIcon, condition);
    }
}
