package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;

/** {@code mythbound:projectile_accuracy}: arrows fly exactly where the player looks, while {@code condition} holds. */
public record ProjectileAccuracyAbility(Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<ProjectileAccuracyAbility> CODEC = AbilityConditions.CODEC.optionalFieldOf("condition")
            .xmap(ProjectileAccuracyAbility::new, ProjectileAccuracyAbility::condition);

    @Override
    public MapCodec<ProjectileAccuracyAbility> codec() {
        return CODEC;
    }

    @Override
    public boolean accurateProjectiles(AbilityContext context) {
        return condition.isEmpty() || condition.get().test(context);
    }
}
