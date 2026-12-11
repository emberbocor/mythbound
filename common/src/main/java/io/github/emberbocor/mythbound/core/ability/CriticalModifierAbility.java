package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;

/**
 * {@code mythbound:critical_modifier}: the extra damage of critical hits is multiplied by {@code multiplier}
 * (1.2 = a 50% bonus becomes 60%), while {@code condition} holds for the victim.
 */
public record CriticalModifierAbility(float multiplier, Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<CriticalModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 100).fieldOf("multiplier").forGetter(CriticalModifierAbility::multiplier),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(CriticalModifierAbility::condition)
    ).apply(instance, CriticalModifierAbility::new));

    @Override
    public MapCodec<CriticalModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public float criticalMultiplier(AbilityContext context) {
        return condition.isEmpty() || condition.get().test(context) ? multiplier : 1.0F;
    }
}
