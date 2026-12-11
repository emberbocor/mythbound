package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.Allies;
import io.github.emberbocor.mythbound.core.ability.SummonSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Summoned entities by owner. They are removed (never killed, so nothing drops) when they would die, when their time
 * is up, and when the owner leaves or changes dimension; tagged leftovers are removed when they are loaded again.
 */
public final class Summons {
    public static final String TAG = "mythbound.summon";
    private static final int TAUNT_INTERVAL = 10;
    private static final Map<UUID, List<Summon>> BY_OWNER = new HashMap<>();

    private Summons() {
    }

    public static synchronized boolean summon(ServerPlayer owner, PathType path, SummonSkill skill) {
        ServerLevel level = owner.level();
        List<Summon> summons = BY_OWNER.computeIfAbsent(owner.getUUID(), uuid -> new ArrayList<>());
        summons.removeIf(summon -> !summon.entity().isAlive());
        int mine = (int) summons.stream().filter(summon -> summon.skill().equals(skill)).count();
        if (mine + skill.count() > skill.max() && skill.recast() == SummonSkill.Recast.STACK) {
            return false;
        }
        Iterator<Summon> oldest = summons.iterator();
        while (mine + skill.count() > skill.max() && oldest.hasNext()) {
            Summon summon = oldest.next();
            if (summon.skill().equals(skill)) {
                oldest.remove();
                remove(summon.entity());
                mine--;
            }
        }
        boolean spawned = false;
        for (int i = 0; i < skill.count(); i++) {
            Entity entity = spawn(owner, path, skill, i);
            if (entity != null) {
                summons.add(new Summon(entity, path, skill, level.getGameTime() + skill.duration()));
                spawned = true;
            }
        }
        return spawned;
    }

    @Nullable
    private static Entity spawn(ServerPlayer owner, PathType path, SummonSkill skill, int index) {
        ServerLevel level = owner.level();
        Entity entity = skill.entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (entity == null) {
            return null;
        }
        Vec3 look = owner.getLookAngle().multiply(1, 0, 1);
        look = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
        double angle = skill.count() == 1 ? 0 : (index - (skill.count() - 1) / 2.0) * 0.6;
        Vec3 offset = look.yRot((float) angle).scale(2);
        entity.snapTo(owner.getX() + offset.x, owner.getY(), owner.getZ() + offset.z, owner.getYRot(), 0);
        if (entity instanceof Mob mob) {
            skill.equipmentFor(index).forEach((slot, item) -> {
                mob.setItemSlot(slot, item.create());
                mob.setDropChance(slot, 0);
            });
        }
        if (entity instanceof IronGolem golem) {
            golem.setPlayerCreated(true);
        }
        if (skill.profile().isPresent()) {
            entity.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(owner.getGameProfile()));
        }
        entity.addTag(TAG);
        SummonCredit.bind(entity, owner, skill.killXpMultiplier(), path);
        FreshSpawn.add(level, entity);
        level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.5, entity.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
        return entity;
    }

    public static synchronized boolean isTracked(Entity entity) {
        return find(entity) != null;
    }

    @Nullable
    private static Summon find(Entity entity) {
        for (List<Summon> summons : BY_OWNER.values()) {
            for (Summon summon : summons) {
                if (summon.entity() == entity) {
                    return summon;
                }
            }
        }
        return null;
    }

    /** {@code false} when {@code entity} is a summon: it is removed instead of dying, and its end actions run. */
    public static synchronized boolean allowDeath(LivingEntity entity) {
        if (!entity.entityTags().contains(TAG)) {
            return true;
        }
        Summon summon = find(entity);
        SummonCredit.Binding binding = SummonCredit.binding(entity);
        if (summon != null && binding != null && entity.level().getServer() != null) {
            end(entity.level().getServer().getPlayerList().getPlayer(binding.owner()), summon);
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
                } else if (owner == null || owner.level() != entity.level()) {
                    remove(entity);
                    summons.remove();
                } else if (entity.level().getGameTime() >= summon.until()) {
                    end(owner, summon);
                    remove(entity);
                    summons.remove();
                } else {
                    if (entity instanceof Mob mob && mob.getTarget() != null && (mob.getTarget() == owner || Allies.isAlly(owner, mob.getTarget()))) {
                        mob.setTarget(null);
                    }
                    if (summon.skill().tauntRadius() > 0 && entity instanceof LivingEntity living && entity.tickCount % TAUNT_INTERVAL == 0) {
                        taunt(owner, living, summon.skill().tauntRadius());
                    }
                }
            }
            if (entry.getValue().isEmpty()) {
                owners.remove();
            }
        }
    }

    private static void taunt(ServerPlayer owner, LivingEntity decoy, double radius) {
        for (Mob mob : decoy.level().getEntitiesOfClass(Mob.class, new AABB(decoy.position(), decoy.position()).inflate(radius),
                mob -> mob.isAlive() && mob != decoy && Allies.isEnemy(owner, mob))) {
            if (mob.getTarget() != decoy && !MobControl.isStunned(mob)) {
                mob.setTarget(decoy);
            }
        }
    }

    private static void end(@Nullable ServerPlayer owner, Summon summon) {
        if (owner != null && !summon.skill().onEnd().isEmpty()) {
            AbilityActions.runAll(summon.skill().onEnd(), AbilityContext.of(owner, summon.path()).withTarget(summon.entity()));
        }
    }

    private static void remove(Entity entity) {
        if (entity.level() instanceof ServerLevel level && !entity.isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.5, entity.getZ(), 20, 0.5, 0.5, 0.5, 0.02);
        }
        SummonCredit.unbind(entity);
        entity.discard();
    }

    private record Summon(Entity entity, PathType path, SummonSkill skill, long until) {
    }
}
