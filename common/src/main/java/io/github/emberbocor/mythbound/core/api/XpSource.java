package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A way to earn origin or class XP. Register new types with {@link XpSources#register}. Never called in creative or spectator. */
public interface XpSource {
    MapCodec<? extends XpSource> codec();

    default int onKill(ServerPlayer player, LivingEntity victim, DamageSource source) {
        return 0;
    }

    /** A block the player mined that drops its items. */
    default int onBlockBroken(ServerPlayer player, BlockState state) {
        return 0;
    }

    /** Called every tick. */
    default int onTick(ServerPlayer player, long gameTime) {
        return 0;
    }

    default int onActivity(ServerPlayer player, Activity activity) {
        return 0;
    }

    /** Called when the player uses an active skill of the path this source belongs to. */
    default int onSkillUsed(ServerPlayer player, PathType path) {
        return 0;
    }
}
