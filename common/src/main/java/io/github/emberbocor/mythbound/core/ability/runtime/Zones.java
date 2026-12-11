package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.ZoneSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Active zones. Their marker is a display entity, never a block, so nothing can be taken or broken. */
public final class Zones {
    public static final String TAG = "mythbound.temporary";
    private static final int OUTLINE_INTERVAL = 10;
    private static final List<Zone> ZONES = new ArrayList<>();

    private Zones() {
    }

    public static synchronized void start(ServerPlayer owner, PathType path, ZoneSkill skill, Vec3 center) {
        ServerLevel level = owner.level();
        Entity marker = skill.marker().map(item -> Displays.item(level, item, center.add(0, 1.0, 0), "vertical")).orElse(null);
        ZONES.add(new Zone(owner.getUUID(), level, path, center, skill, level.getGameTime(), marker));
    }

    public static synchronized boolean isTracked(Entity entity) {
        return ZONES.stream().anyMatch(zone -> zone.marker() == entity);
    }

    public static synchronized void tick(MinecraftServer server) {
        Iterator<Zone> iterator = ZONES.iterator();
        while (iterator.hasNext()) {
            Zone zone = iterator.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(zone.owner());
            long age = zone.level().getGameTime() - zone.start();
            ZoneSkill skill = zone.skill();
            if (owner == null || owner.level() != zone.level() || age >= skill.duration() || !run(owner, zone, age)) {
                if (zone.marker() != null) {
                    zone.marker().discard();
                }
                iterator.remove();
            } else if (age % OUTLINE_INTERVAL == 0) {
                Fx.ring(zone.level(), skill.particles(), zone.center(), skill.radius());
            }
        }
    }

    /** Runs the zone for this tick; {@code false} when it is used up (a trap that went off). */
    private static boolean run(ServerPlayer owner, Zone zone, long age) {
        ZoneSkill skill = zone.skill();
        boolean enter = skill.trigger() == ZoneSkill.Trigger.ENTER;
        if (!enter && age % skill.interval() != 0) {
            return true;
        }
        List<LivingEntity> inside = zone.level().getEntitiesOfClass(LivingEntity.class, new AABB(zone.center(), zone.center()).inflate(skill.radius()),
                entity -> entity.position().distanceTo(zone.center()) <= skill.radius() && skill.targets().matches(owner, entity));
        if (enter && inside.isEmpty()) {
            return true;
        }
        AbilityContext base = AbilityContext.of(owner, zone.path());
        for (LivingEntity target : inside) {
            AbilityActions.runAll(skill.actions(), base.withTarget(target));
        }
        return !enter;
    }

    private record Zone(UUID owner, ServerLevel level, PathType path, Vec3 center, ZoneSkill skill, long start, @Nullable Entity marker) {
    }
}
