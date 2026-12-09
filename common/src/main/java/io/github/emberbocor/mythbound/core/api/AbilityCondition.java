package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

/** A requirement checked against an {@link AbilityContext}. Register new types with {@link AbilityConditions#register}. */
public interface AbilityCondition {
    MapCodec<? extends AbilityCondition> codec();

    boolean test(AbilityContext context);
}
