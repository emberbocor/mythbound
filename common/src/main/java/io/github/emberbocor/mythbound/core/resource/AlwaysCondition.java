package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.MapCodec;

import io.github.emberbocor.mythbound.core.api.ResourceCondition;
import net.minecraft.server.level.ServerPlayer;

/** {@code mythbound:always}. */
public final class AlwaysCondition implements ResourceCondition {
    public static final AlwaysCondition INSTANCE = new AlwaysCondition();
    public static final MapCodec<AlwaysCondition> CODEC = MapCodec.unit(INSTANCE);

    private AlwaysCondition() {
    }

    @Override
    public MapCodec<AlwaysCondition> codec() {
        return CODEC;
    }

    @Override
    public boolean test(ServerPlayer player, boolean inCombat) {
        return true;
    }
}
