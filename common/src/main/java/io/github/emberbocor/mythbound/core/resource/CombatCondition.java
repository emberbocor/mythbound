package io.github.emberbocor.mythbound.core.resource;

import com.mojang.serialization.MapCodec;

import io.github.emberbocor.mythbound.core.api.ResourceCondition;
import net.minecraft.server.level.ServerPlayer;

/** {@code mythbound:in_combat} and {@code mythbound:out_of_combat}. */
public final class CombatCondition implements ResourceCondition {
    public static final CombatCondition IN_COMBAT = new CombatCondition(true);
    public static final CombatCondition OUT_OF_COMBAT = new CombatCondition(false);
    public static final MapCodec<CombatCondition> IN_COMBAT_CODEC = MapCodec.unit(IN_COMBAT);
    public static final MapCodec<CombatCondition> OUT_OF_COMBAT_CODEC = MapCodec.unit(OUT_OF_COMBAT);

    private final boolean inCombat;

    private CombatCondition(boolean inCombat) {
        this.inCombat = inCombat;
    }

    @Override
    public MapCodec<CombatCondition> codec() {
        return inCombat ? IN_COMBAT_CODEC : OUT_OF_COMBAT_CODEC;
    }

    @Override
    public boolean test(ServerPlayer player, boolean playerInCombat) {
        return playerInCombat == inCombat;
    }
}
