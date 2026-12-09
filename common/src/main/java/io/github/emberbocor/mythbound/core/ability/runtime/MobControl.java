package io.github.emberbocor.mythbound.core.ability.runtime;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Stunned and taunted mobs. A stunned entity gets Slowness X, loses its target every tick and its damage is cancelled. */
public final class MobControl {
    private static final int STUN_SLOWNESS = 9;
    private static final Map<LivingEntity, Long> STUNS = new WeakHashMap<>();
    private static final Map<Mob, Taunt> TAUNTS = new WeakHashMap<>();

    private MobControl() {
    }

    public static synchronized void stun(LivingEntity entity, int ticks, ServerPlayer source) {
        entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, STUN_SLOWNESS, false, true, true), source);
        STUNS.put(entity, entity.level().getGameTime() + ticks);
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
    }

    public static synchronized boolean isStunned(@Nullable Entity entity) {
        Long until = entity == null ? null : STUNS.get(entity);
        return until != null && until > entity.level().getGameTime();
    }

    public static synchronized void taunt(Mob mob, ServerPlayer player, int ticks) {
        mob.setTarget(player);
        TAUNTS.put(mob, new Taunt(player.getUUID(), mob.level().getGameTime() + ticks));
    }

    public static synchronized void tick() {
        Iterator<Map.Entry<LivingEntity, Long>> stuns = STUNS.entrySet().iterator();
        while (stuns.hasNext()) {
            Map.Entry<LivingEntity, Long> entry = stuns.next();
            LivingEntity entity = entry.getKey();
            if (!entity.isAlive() || entry.getValue() <= entity.level().getGameTime()) {
                stuns.remove();
            } else if (entity instanceof Mob mob) {
                mob.setTarget(null);
                mob.getNavigation().stop();
            }
        }
        Iterator<Map.Entry<Mob, Taunt>> taunts = TAUNTS.entrySet().iterator();
        while (taunts.hasNext()) {
            Map.Entry<Mob, Taunt> entry = taunts.next();
            Mob mob = entry.getKey();
            Entity player = mob.level().getPlayerByUUID(entry.getValue().player());
            if (!mob.isAlive() || entry.getValue().until() <= mob.level().getGameTime() || !(player instanceof ServerPlayer target) || !target.isAlive()) {
                taunts.remove();
            } else if (mob.getTarget() != target && !isStunned(mob)) {
                mob.setTarget(target);
            }
        }
    }

    private record Taunt(UUID player, long until) {
    }
}
