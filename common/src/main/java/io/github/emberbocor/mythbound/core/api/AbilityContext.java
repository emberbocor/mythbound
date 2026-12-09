package io.github.emberbocor.mythbound.core.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Who uses an ability, for which path, and the other entity and damage involved, if any. */
public record AbilityContext(ServerPlayer player, PathType path, @Nullable Entity target, @Nullable DamageSource source, float amount) {
    public static AbilityContext of(ServerPlayer player, PathType path) {
        return new AbilityContext(player, path, null, null, 0);
    }

    public AbilityContext withTarget(@Nullable Entity newTarget) {
        return new AbilityContext(player, path, newTarget, source, amount);
    }

    public ServerLevel level() {
        return player.level();
    }
}
