package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.ZoneSkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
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

    public static synchronized void start(ServerPlayer owner, PathType path, ZoneSkill skill) {
        ServerLevel level = owner.level();
        Vec3 center = owner.position();
        Entity marker = skill.marker().map(item -> spawnMarker(level, item, center)).orElse(null);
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
            if (owner == null || owner.level() != zone.level() || age >= zone.skill().duration()) {
                if (zone.marker() != null) {
                    zone.marker().discard();
                }
                iterator.remove();
                continue;
            }
            ZoneSkill skill = zone.skill();
            if (age % OUTLINE_INTERVAL == 0) {
                Fx.ring(zone.level(), skill.particles(), zone.center(), skill.radius());
            }
            if (age % skill.interval() == 0) {
                AbilityContext base = AbilityContext.of(owner, zone.path());
                for (LivingEntity target : zone.level().getEntitiesOfClass(LivingEntity.class,
                        new AABB(zone.center(), zone.center()).inflate(skill.radius()),
                        entity -> entity.position().distanceTo(zone.center()) <= skill.radius() && skill.targets().matches(owner, entity))) {
                    AbilityActions.runAll(skill.actions(), base.withTarget(target));
                }
            }
        }
    }

    @Nullable
    private static Entity spawnMarker(ServerLevel level, net.minecraft.resources.Identifier item, Vec3 center) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", item.toString());
        stack.putInt("count", 1);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(EntityType.ITEM_DISPLAY).toString());
        tag.put("item", stack);
        tag.putString("billboard", "vertical");
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(TAG));
        tag.put("Tags", tags);
        Entity marker = EntityType.loadEntityRecursive(tag, level, EntitySpawnReason.TRIGGERED, entity -> {
            entity.snapTo(center.x, center.y + 1.0, center.z, 0, 0);
            return entity;
        });
        if (marker != null) {
            level.addFreshEntity(marker);
        }
        return marker;
    }

    private record Zone(UUID owner, ServerLevel level, PathType path, Vec3 center, ZoneSkill skill, long start, @Nullable Entity marker) {
    }
}
