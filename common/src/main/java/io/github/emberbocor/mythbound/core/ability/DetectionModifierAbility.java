package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;

/** {@code mythbound:detection_modifier}: mobs notice the player from {@code multiplier} times their normal distance, while {@code condition} holds. */
public record DetectionModifierAbility(double multiplier, Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<DetectionModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 10).fieldOf("multiplier").forGetter(DetectionModifierAbility::multiplier),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(DetectionModifierAbility::condition)
    ).apply(instance, DetectionModifierAbility::new));

    @Override
    public MapCodec<DetectionModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public double detectionMultiplier(AbilityContext context) {
        return condition.isEmpty() || condition.get().test(context) ? multiplier : 1.0;
    }
}
