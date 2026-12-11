package io.github.emberbocor.mythbound.core.ability.runtime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import io.github.emberbocor.mythbound.core.ability.Aim;
import io.github.emberbocor.mythbound.core.ability.ProjectileSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Spell projectiles: item displays moved by the server, with block and entity hits. */
public final class Missiles {
    private static final int RETARGET_INTERVAL = 5;
    private static final List<Missile> MISSILES = new ArrayList<>();

    private Missiles() {
    }

    public static synchronized boolean launch(ServerPlayer owner, PathType path, ProjectileSkill skill) {
        ServerLevel level = owner.level();
        ProjectileSkill.Flight flight = skill.flight();
        int count = skill.count() + (skill.extraCount() > 0 ? owner.getRandom().nextInt(skill.extraCount() + 1) : 0);
        boolean launched = false;
        for (int i = 0; i < count; i++) {
            Vec3 start;
            Vec3 direction;
            if (flight.from() == ProjectileSkill.From.SKY) {
                Vec3 target = Aim.point(owner, flight.range());
                Vec3 offset = count == 1 ? Vec3.ZERO : new Vec3(owner.getRandom().nextGaussian(), 0, owner.getRandom().nextGaussian()).scale(1.5);
                start = target.add(offset).add(0, flight.height(), 0);
                direction = target.add(offset).subtract(start).normalize();
            } else {
                start = owner.getEyePosition().add(owner.getLookAngle().scale(0.8)).subtract(0, 0.2, 0);
                direction = spread(owner, owner.getLookAngle(), skill.spread(), i, count);
            }
            Entity display = skill.item().map(item -> Displays.item(level, item, start, "center", 1, skill.glint())).orElseGet(() -> Displays.marker(level, start));
            if (display != null) {
                double range = flight.from() == ProjectileSkill.From.SKY ? flight.height() * 2 : flight.range();
                MISSILES.add(new Missile(owner.getUUID(), level, path, skill, display, direction.scale(flight.speed()), range, new HashSet<>(),
                        new double[] {0}, new Entity[1]));
                launched = true;
            }
        }
        return launched;
    }

    private static Vec3 spread(ServerPlayer owner, Vec3 look, double degrees, int index, int count) {
        if (degrees <= 0 || count == 1) {
            return look;
        }
        double yaw = Math.toRadians((index - (count - 1) / 2.0) * degrees / (count - 1));
        double pitch = Math.toRadians((owner.getRandom().nextDouble() - 0.5) * degrees * 0.3);
        return look.yRot((float) yaw).xRot((float) pitch).normalize();
    }

    public static synchronized boolean isTracked(Entity entity) {
        return MISSILES.stream().anyMatch(missile -> missile.display() == entity);
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Missile> iterator = MISSILES.iterator();
        while (iterator.hasNext()) {
            Missile missile = iterator.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(missile.owner());
            if (owner == null || owner.level() != missile.level() || !missile.display().isAlive() || !fly(owner, missile)) {
                missile.display().discard();
                iterator.remove();
            }
        }
    }

    /** Moves the missile one tick; {@code false} when it is done. */
    private static boolean fly(ServerPlayer owner, Missile missile) {
        ProjectileSkill skill = missile.skill();
        ProjectileSkill.Flight flight = skill.flight();
        ServerLevel level = missile.level();
        Entity display = missile.display();
        Vec3 pos = display.position();
        Vec3 velocity = missile.velocity()[0];
        if (flight.homing() > 0) {
            if (display.tickCount % RETARGET_INTERVAL == 0 || missile.target()[0] == null || !missile.target()[0].isAlive()) {
                missile.target()[0] = nearest(owner, missile, pos, flight.homingRange());
            }
            Entity target = missile.target()[0];
            if (target != null) {
                Vec3 to = target.getBoundingBox().getCenter().subtract(pos).normalize();
                velocity = velocity.normalize().lerp(to, flight.homing()).normalize().scale(flight.speed());
            }
        }
        velocity = velocity.subtract(0, flight.gravity(), 0);
        missile.velocity()[0] = velocity;
        Vec3 next = pos.add(velocity);
        HitResult block = level.clip(new ClipContext(pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 end = block.getType() == HitResult.Type.MISS ? next : block.getLocation();
        AbilityContext base = AbilityContext.of(owner, missile.path());
        List<LivingEntity> hits = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, end).inflate(skill.hitRadius() + 1),
                entity -> !missile.hit().contains(entity.getUUID()) && skill.targets().matches(owner, entity)
                        && entity.getBoundingBox().inflate(skill.hitRadius()).clip(pos, end).isPresent()));
        hits.sort(Comparator.comparingDouble(entity -> entity.distanceToSqr(pos)));
        for (LivingEntity entity : hits) {
            missile.hit().add(entity.getUUID());
            AbilityActions.runAll(skill.onHit(), base.withTarget(entity));
            if (missile.hit().size() > skill.pierce()) {
                display.setPos(entity.getBoundingBox().getCenter());
                impact(base, missile);
                return false;
            }
        }
        display.setPos(end);
        Fx.particles(level, skill.particles(), end.x, end.y, end.z);
        missile.travelled()[0] += end.distanceTo(pos);
        if (block.getType() != HitResult.Type.MISS) {
            impact(base, missile);
            return false;
        }
        return missile.travelled()[0] < missile.range();
    }

    private static void impact(AbilityContext base, Missile missile) {
        AbilityActions.runAll(missile.skill().onImpact(), base.withTarget(missile.display()));
    }

    @Nullable
    private static LivingEntity nearest(ServerPlayer owner, Missile missile, Vec3 pos, double range) {
        return missile.level().getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(range),
                        entity -> !missile.hit().contains(entity.getUUID()) && missile.skill().targets().matches(owner, entity))
                .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(pos))).orElse(null);
    }

    private record Missile(UUID owner, ServerLevel level, PathType path, ProjectileSkill skill, Entity display, Vec3[] velocity, double range,
                           Set<UUID> hit, double[] travelled, Entity[] target) {
        Missile(UUID owner, ServerLevel level, PathType path, ProjectileSkill skill, Entity display, Vec3 velocity, double range,
                Set<UUID> hit, double[] travelled, Entity[] target) {
            this(owner, level, path, skill, display, new Vec3[] {velocity}, range, hit, travelled, target);
        }
    }
}
