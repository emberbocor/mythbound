package io.github.emberbocor.mythbound.core.api;

import org.jetbrains.annotations.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Something that happened to a player that may fill or drain a resource bar. */
public record ResourceEvent(Kind kind, ServerPlayer player, float amount, @Nullable Entity other) {
    public enum Kind {
        /** The player hurt {@code other} for {@code amount}. */
        DEAL_DAMAGE,
        /** The player took {@code amount} damage, {@code other} is the attacker if any. */
        TAKE_DAMAGE,
        /** The player killed {@code other}. */
        KILL,
        /** A projectile of the player hit {@code other}; {@code amount} is the hit streak (1 for a first hit). */
        PROJECTILE_HIT,
        /** Every tick, {@code amount} is 1. */
        TICK
    }
}
