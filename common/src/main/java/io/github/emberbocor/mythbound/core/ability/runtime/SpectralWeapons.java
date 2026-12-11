package io.github.emberbocor.mythbound.core.ability.runtime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.emberbocor.mythbound.core.ability.Allies;
import io.github.emberbocor.mythbound.core.ability.SpectralWeaponSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import io.github.emberbocor.mythbound.core.registry.MythboundDamageTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Floating weapons that circle their owner and strike the owner's foes. */
public final class SpectralWeapons {
    private static final int STRIKE_TICKS = 4;
    private static final int LAST_HIT_MEMORY = 100;
    private static final double ORBIT_RADIUS = 1.4;
    private static final Map<UUID, List<Blade>> BY_OWNER = new HashMap<>();

    private SpectralWeapons() {
    }

    public static synchronized boolean summon(ServerPlayer owner, PathType path, SpectralWeaponSkill skill) {
        List<Blade> blades = BY_OWNER.computeIfAbsent(owner.getUUID(), uuid -> new ArrayList<>());
        blades.removeIf(blade -> !blade.display().isAlive());
        List<Blade> same = blades.stream().filter(blade -> blade.skill().equals(skill)).toList();
        if (same.size() >= skill.max()) {
            Blade oldest = same.getFirst();
            blades.remove(oldest);
            remove(oldest.display());
        }
        ServerLevel level = owner.level();
        Entity display = Displays.item(level, skill.item(), owner.position().add(0, 1.6, 0), "fixed", 2, true);
        if (display == null) {
            return false;
        }
        SummonCredit.bind(display, owner, skill.killXpMultiplier(), path);
        long time = level.getGameTime();
        blades.add(new Blade(display, path, skill, time + skill.duration(), new long[] {time + skill.attackInterval(), 0}));
        Fx.particles(level, skill.particles(), display.getX(), display.getY(), display.getZ());
        return true;
    }

    public static synchronized boolean isTracked(Entity entity) {
        return BY_OWNER.values().stream().flatMap(List::stream).anyMatch(blade -> blade.display() == entity);
    }

    public static synchronized void removeAll(ServerPlayer owner) {
        List<Blade> blades = BY_OWNER.remove(owner.getUUID());
        if (blades != null) {
            blades.forEach(blade -> remove(blade.display()));
        }
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, List<Blade>>> owners = BY_OWNER.entrySet().iterator();
        while (owners.hasNext()) {
            Map.Entry<UUID, List<Blade>> entry = owners.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
            List<Blade> blades = entry.getValue();
            Iterator<Blade> iterator = blades.iterator();
            int index = 0;
            while (iterator.hasNext()) {
                Blade blade = iterator.next();
                Entity display = blade.display();
                if (owner == null || !owner.isAlive() || !display.isAlive() || owner.level() != display.level()
                        || display.level().getGameTime() >= blade.until()) {
                    remove(display);
                    iterator.remove();
                } else {
                    tick(owner, blade, index++, blades.size());
                }
            }
            if (blades.isEmpty()) {
                owners.remove();
            }
        }
    }

    private static void tick(ServerPlayer owner, Blade blade, int index, int count) {
        ServerLevel level = owner.level();
        long time = level.getGameTime();
        long[] timers = blade.timers();
        if (time < timers[1]) {
            return;
        }
        SpectralWeaponSkill skill = blade.skill();
        if (time >= timers[0]) {
            LivingEntity target = target(owner, skill.range());
            if (target != null) {
                strike(owner, blade, target);
                timers[0] = time + skill.attackInterval();
                timers[1] = time + STRIKE_TICKS;
                return;
            }
        }
        double angle = Math.toRadians(time * 6 + index * 360.0 / count);
        Vec3 pos = owner.position().add(Math.cos(angle) * ORBIT_RADIUS, 1.6 + Math.sin(time * 0.15 + index) * 0.1, Math.sin(angle) * ORBIT_RADIUS);
        blade.display().setPos(pos);
        blade.display().setYRot((float) Math.toDegrees(angle) + 90);
    }

    private static void strike(ServerPlayer owner, Blade blade, LivingEntity target) {
        ServerLevel level = owner.level();
        Entity display = blade.display();
        Vec3 at = target.getBoundingBox().getCenter();
        Vec3 from = display.position();
        Vec3 dir = at.subtract(from);
        display.setPos(at.subtract(dir.normalize().scale(0.6)));
        display.setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
        SpectralWeaponSkill skill = blade.skill();
        DamageSource source = new DamageSource(MythboundDamageTypes.holder(level, MythboundDamageTypes.SKILL), display, owner);
        if (skill.damage() > 0) {
            AbilityRuntime.skillDamage(() -> target.hurtServer(level, source, skill.damage()));
        }
        AbilityActions.runAll(skill.onHit(), new AbilityContext(owner, blade.path(), target, source, skill.damage()));
        Fx.particles(level, skill.particles(), at.x, at.y, at.z);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    /** The mob the owner hit last (recently and within range), or else the nearest mob after the owner. */
    @Nullable
    private static LivingEntity target(ServerPlayer owner, double range) {
        LivingEntity last = owner.getLastHurtMob();
        if (last != null && last.isAlive() && owner.tickCount - owner.getLastHurtMobTimestamp() < LAST_HIT_MEMORY
                && last.distanceTo(owner) <= range && !Allies.isAlly(owner, last) && last != owner) {
            return last;
        }
        return owner.level().getEntitiesOfClass(Mob.class, new AABB(owner.position(), owner.position()).inflate(range),
                        mob -> mob.isAlive() && mob.getTarget() == owner)
                .stream().min(Comparator.comparingDouble(mob -> mob.distanceToSqr(owner))).orElse(null);
    }

    private static void remove(Entity display) {
        if (display.level() instanceof ServerLevel level && !display.isRemoved()) {
            level.sendParticles(ParticleTypes.ENCHANT, display.getX(), display.getY(), display.getZ(), 10, 0.2, 0.2, 0.2, 0.5);
        }
        SummonCredit.unbind(display);
        display.discard();
    }

    /** {@code timers}: next strike tick, end of the current strike pose. */
    private record Blade(Entity display, PathType path, SpectralWeaponSkill skill, long until, long[] timers) {
    }
}
