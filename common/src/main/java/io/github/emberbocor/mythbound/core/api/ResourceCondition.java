package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.server.level.ServerPlayer;

/** Decides whether a regen rule of a resource bar runs. Register new types with {@link ResourceConditions#register}. */
public interface ResourceCondition {
    MapCodec<? extends ResourceCondition> codec();

    boolean test(ServerPlayer player, boolean inCombat);
}
