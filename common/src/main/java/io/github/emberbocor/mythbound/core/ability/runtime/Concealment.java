package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.registry.MythboundEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.phys.AABB;

/**
 * Players with the {@code mythbound:concealed} effect are unseen by mobs: their visibility is 0, and mobs near them
 * forget them as a target every tick.
 */
public final class Concealment {
    private static final double RANGE = 32;

    private Concealment() {
    }

    public static boolean isConcealed(LivingEntity entity) {
        return entity.hasEffect(MythboundEffects.holder(MythboundEffects.CONCEALED));
    }

    public static void conceal(ServerPlayer player, int duration, boolean breaksOnAttack) {
        player.addEffect(new MobEffectInstance(MythboundEffects.holder(MythboundEffects.CONCEALED), duration, 0, false, false, true));
        AbilityRuntime.state(player).concealBreaksOnAttack = breaksOnAttack;
        forget(player);
    }

    /** The player attacked: a concealment that breaks on attack ends. */
    public static void attacked(ServerPlayer player) {
        AbilityState state = AbilityRuntime.state(player);
        if (state.concealBreaksOnAttack) {
            state.concealBreaksOnAttack = false;
            player.removeEffect(MythboundEffects.holder(MythboundEffects.CONCEALED));
        }
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isConcealed(player)) {
                forget(player);
            }
        }
    }

    /** Mobs near {@code player} that target it lose it as a target. */
    public static void forget(ServerPlayer player) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, new AABB(player.position(), player.position()).inflate(RANGE),
                mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
            if (mob.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }
}
