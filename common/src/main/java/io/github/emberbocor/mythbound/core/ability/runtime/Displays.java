package io.github.emberbocor.mythbound.core.ability.runtime;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Display entities used as skill visuals (markers, thrown knives, rising spikes). They cannot be taken or broken, may
 * move for a few ticks (the client interpolates) and are removed when their time is up; leftovers tagged
 * {@link Zones#TAG} are removed when loaded again.
 */
public final class Displays {
    private static final List<Moving> MOVING = new ArrayList<>();

    private Displays() {
    }

    /** An item display that stays until its owner discards it. */
    @Nullable
    public static Entity item(ServerLevel level, Identifier item, Vec3 pos, String billboard) {
        return item(level, item, pos, billboard, 0, false);
    }

    /**
     * An item display that stays until its owner discards it; the client smooths moves over {@code teleportDuration}
     * ticks, and {@code glint} adds the enchantment shimmer.
     */
    @Nullable
    public static Entity item(ServerLevel level, Identifier item, Vec3 pos, String billboard, int teleportDuration, boolean glint) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", item.toString());
        stack.putInt("count", 1);
        if (glint) {
            CompoundTag components = new CompoundTag();
            components.putBoolean("minecraft:enchantment_glint_override", true);
            stack.put("components", components);
        }
        CompoundTag tag = base(EntityType.ITEM_DISPLAY);
        tag.put("item", stack);
        tag.putString("billboard", billboard);
        if (teleportDuration > 0) {
            tag.putInt("teleport_duration", teleportDuration);
        }
        return spawn(level, tag, pos, 0);
    }

    /** An invisible marker (never sent to clients) that stays until its owner discards it. */
    @Nullable
    public static Entity marker(ServerLevel level, Vec3 pos) {
        return spawn(level, base(EntityType.MARKER), pos, 0);
    }

    /** An item display that flies from {@code pos} with {@code velocity} blocks per tick for {@code life} ticks. */
    public static synchronized void flyingItem(ServerLevel level, Identifier item, Vec3 pos, Vec3 velocity, int life) {
        CompoundTag stack = new CompoundTag();
        stack.putString("id", item.toString());
        stack.putInt("count", 1);
        CompoundTag tag = base(EntityType.ITEM_DISPLAY);
        tag.put("item", stack);
        tag.putInt("teleport_duration", 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
        Entity entity = spawn(level, tag, pos, yaw);
        if (entity != null) {
            MOVING.add(new Moving(entity, velocity, life, life, level.getGameTime() + life));
        }
    }

    /** A block display that rises out of the ground at {@code pos} (its lower corner) and stays for {@code life} ticks. */
    public static synchronized void risingBlock(ServerLevel level, BlockState state, Vec3 pos, int life) {
        CompoundTag tag = base(EntityType.BLOCK_DISPLAY);
        tag.put("block_state", NbtUtils.writeBlockState(state));
        tag.putInt("teleport_duration", 3);
        Entity entity = spawn(level, tag, pos.subtract(0, 1, 0), 0);
        if (entity != null) {
            MOVING.add(new Moving(entity, new Vec3(0, 1.0 / 3, 0), 3, life, level.getGameTime() + life));
        }
    }

    public static synchronized boolean isTracked(Entity entity) {
        return MOVING.stream().anyMatch(moving -> moving.entity() == entity);
    }

    public static synchronized void tick() {
        Iterator<Moving> iterator = MOVING.iterator();
        while (iterator.hasNext()) {
            Moving moving = iterator.next();
            Entity entity = moving.entity();
            if (!entity.isAlive() || entity.level().getGameTime() >= moving.until()) {
                entity.discard();
                iterator.remove();
            } else if (moving.until() - entity.level().getGameTime() > moving.life() - moving.moveTicks()) {
                entity.setPos(entity.position().add(moving.velocity()));
            }
        }
    }

    private static CompoundTag base(EntityType<?> type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(type).toString());
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(Zones.TAG));
        tag.put("Tags", tags);
        return tag;
    }

    @Nullable
    private static Entity spawn(ServerLevel level, CompoundTag tag, Vec3 pos, float yaw) {
        Entity entity = EntityType.loadEntityRecursive(tag, level, EntitySpawnReason.TRIGGERED, loaded -> {
            loaded.snapTo(pos.x, pos.y, pos.z, yaw, 0);
            return loaded;
        });
        if (entity != null) {
            FreshSpawn.add(level, entity);
        }
        return entity;
    }

    private record Moving(Entity entity, Vec3 velocity, int moveTicks, int life, long until) {
    }
}
