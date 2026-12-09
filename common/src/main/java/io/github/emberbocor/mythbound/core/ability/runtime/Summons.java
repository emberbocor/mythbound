package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.Allies;
import io.github.emberbocor.mythbound.core.ability.SummonSkill;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.Vec3;

/**
 * Summoned entities by owner. They are removed (never killed, so nothing drops) when they would die, when their time
 * is up, and when the owner leaves or changes dimension; tagged leftovers are removed when they are loaded again.
 */
public final class Summons {
    public static final String TAG = "mythbound.summon";
    private static final Map<UUID, List<Summon>> BY_OWNER = new HashMap<>();

    private Summons() {
    }

    public static synchronized boolean summon(ServerPlayer owner, SummonSkill skill) {
        ServerLevel level = owner.level();
        List<Summon> summons = BY_OWNER.computeIfAbsent(owner.getUUID(), uuid -> new ArrayList<>());
        summons.removeIf(summon -> !summon.entity().isAlive());
        if (summons.size() >= skill.max()) {
            if (skill.recast() == SummonSkill.Recast.STACK) {
                return false;
            }
            remove(summons.removeFirst().entity());
        }
        Entity entity = skill.entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (entity == null) {
            return false;
        }
        Vec3 look = owner.getLookAngle().multiply(1, 0, 1);
        Vec3 pos = owner.position().add(look.lengthSqr() < 1.0E-4 ? Vec3.ZERO : look.normalize().scale(2));
        entity.snapTo(pos.x, owner.getY(), pos.z, owner.getYRot(), 0);
        if (entity instanceof Mob mob) {
            skill.equipment().forEach((slot, item) -> {
                mob.setItemSlot(slot, item.create());
                mob.setDropChance(slot, 0);
            });
        }
        if (entity instanceof IronGolem golem) {
            golem.setPlayerCreated(true);
        }
        entity.addTag(TAG);
        SummonCredit.bind(entity, owner, skill.killXpMultiplier());
        summons.add(new Summon(entity, level.getGameTime() + skill.duration()));
        level.addFreshEntity(entity);
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.5, entity.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
        return true;
    }

    public static synchronized boolean isTracked(Entity entity) {
        for (List<Summon> summons : BY_OWNER.values()) {
            for (Summon summon : summons) {
                if (summon.entity() == entity) {
                    return true;
                }
            }
        }
        return false;
    }

    /** {@code false} when {@code entity} is a summon: it is removed instead of dying. */
    public static synchronized boolean allowDeath(LivingEntity entity) {
        if (!entity.entityTags().contains(TAG)) {
            return true;
        }
        remove(entity);
        return false;
    }

    public static synchronized void removeAll(ServerPlayer owner) {
        List<Summon> summons = BY_OWNER.remove(owner.getUUID());
        if (summons != null) {
            summons.forEach(summon -> remove(summon.entity()));
        }
    }

    /** The owner hit or was hit by {@code other}: summons that are mobs attack it. */
    public static synchronized void ownerFought(ServerPlayer owner, Entity other) {
        List<Summon> summons = BY_OWNER.get(owner.getUUID());
        if (summons == null || !(other instanceof LivingEntity target) || Allies.isAlly(owner, other)) {
            return;
        }
        for (Summon summon : summons) {
            if (summon.entity() instanceof Mob mob && mob != target && mob.isAlive()) {
                mob.setTarget(target);
            }
        }
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, List<Summon>>> owners = BY_OWNER.entrySet().iterator();
        while (owners.hasNext()) {
            Map.Entry<UUID, List<Summon>> entry = owners.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
            Iterator<Summon> summons = entry.getValue().iterator();
            while (summons.hasNext()) {
                Summon summon = summons.next();
                Entity entity = summon.entity();
                if (!entity.isAlive()) {
                    summons.remove();
                } else if (owner == null || owner.level() != entity.level() || entity.level().getGameTime() >= summon.until()) {
                    remove(entity);
                    summons.remove();
                } else if (entity instanceof Mob mob && mob.getTarget() != null
                        && (mob.getTarget() == owner || Allies.isAlly(owner, mob.getTarget()))) {
                    mob.setTarget(null);
                }
            }
            if (entry.getValue().isEmpty()) {
                owners.remove();
            }
        }
    }

    private static void remove(Entity entity) {
        if (entity.level() instanceof ServerLevel level && !entity.isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.5, entity.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
        }
        SummonCredit.unbind(entity);
        entity.discard();
    }

    private record Summon(Entity entity, long until) {
    }
}
