package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.ResourceCondition;
import net.minecraft.server.level.ServerPlayer;

/** {@code mythbound:food_full}: the hunger bar is full. */
public final class FoodFullCondition implements ResourceCondition {
    public static final FoodFullCondition INSTANCE = new FoodFullCondition();
    public static final MapCodec<FoodFullCondition> CODEC = MapCodec.unit(INSTANCE);

    private FoodFullCondition() {
    }

    @Override
    public MapCodec<FoodFullCondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(ServerPlayer player, boolean inCombat) {
        return player.getFoodData().getFoodLevel() >= 20;
    }
}
