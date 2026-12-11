package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.ResourceCondition;
import net.minecraft.server.level.ServerPlayer;

/** {@code mythbound:condition}: any ability condition (sprinting, standing still, sky visible, ...) as a regen condition. */
public record AbilityConditionResource(AbilityCondition condition) implements ResourceCondition {
    public static final MapCodec<AbilityConditionResource> CODEC = AbilityConditions.CODEC.fieldOf("condition")
            .xmap(AbilityConditionResource::new, AbilityConditionResource::condition);

    @Override
    public MapCodec<AbilityConditionResource> codec() {
        return CODEC;
    }

    @Override
    public boolean test(ServerPlayer player, boolean inCombat) {
        return condition.test(AbilityContext.of(player, PathType.ORIGIN));
    }
}
