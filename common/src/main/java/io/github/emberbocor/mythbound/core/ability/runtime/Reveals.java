package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.RevealSkill;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Glow seen by one player only: entity glow flags and outline entities for blocks are sent only to that player, after
 * all other updates of the tick, so the shared entity data of everyone else never changes.
 */
public final class Reveals {
    private static final byte GLOWING = 0x40;
    private static final List<Reveal> REVEALS = new ArrayList<>();

    private Reveals() {
    }

    public static synchronized boolean start(ServerPlayer player, RevealSkill skill) {
        ServerLevel level = player.level();
        List<Entity> entities = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                new AABB(player.position(), player.position()).inflate(skill.radius()),
                entity -> entity != player && entity.isAlive() && entity.distanceTo(player) <= skill.radius()
                        && skill.entities().map(filter -> filter.matchesAny(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(entity.getType())))
                        .orElse(!(entity instanceof Player))));
        IntList outlines = new IntArrayList();
        skill.blocks().ifPresent(filter -> {
            BlockPos center = player.blockPosition();
            for (BlockPos pos : BlockPos.withinManhattan(center, skill.blockRadius(), skill.blockRadius(), skill.blockRadius())) {
                if (outlines.size() >= skill.maxBlocks()) {
                    break;
                }
                BlockState state = level.getBlockState(pos);
                if (!state.isAir() && filter.matchesAny(BuiltInRegistries.BLOCK.wrapAsHolder(state.getBlock()))) {
                    int id = sendOutline(player, state, pos);
                    if (id >= 0) {
                        outlines.add(id);
                    }
                }
            }
        });
        if (entities.isEmpty() && outlines.isEmpty()) {
            return false;
        }
        REVEALS.add(new Reveal(player.getUUID(), level, level.getGameTime() + skill.duration(), entities, outlines));
        return true;
    }

    /** Called at the end of every server tick. */
    public static synchronized void tick(MinecraftServer server) {
        Iterator<Reveal> iterator = REVEALS.iterator();
        while (iterator.hasNext()) {
            Reveal reveal = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(reveal.player());
            if (player == null || player.level() != reveal.level()) {
                iterator.remove();
                continue;
            }
            boolean ended = reveal.level().getGameTime() >= reveal.until();
            for (Entity entity : reveal.entities()) {
                if (ended && REVEALS.stream().anyMatch(other -> other != reveal && other.player().equals(reveal.player())
                        && other.until() > reveal.level().getGameTime() && other.entities().contains(entity))) {
                    continue;
                }
                if (entity.isAlive() && entity.level() == reveal.level()) {
                    byte flags = flags(entity);
                    player.connection.send(new ClientboundSetEntityDataPacket(entity.getId(),
                            List.of(new SynchedEntityData.DataValue<>(0, EntityDataSerializers.BYTE, ended ? flags : (byte) (flags | GLOWING)))));
                }
            }
            if (ended) {
                if (!reveal.outlines().isEmpty()) {
                    player.connection.send(new ClientboundRemoveEntitiesPacket(reveal.outlines()));
                }
                iterator.remove();
            }
        }
    }

    private static byte flags(Entity entity) {
        List<SynchedEntityData.DataValue<?>> values = entity.getEntityData().getNonDefaultValues();
        if (values != null) {
            for (SynchedEntityData.DataValue<?> value : values) {
                if (value.id() == 0 && value.value() instanceof Byte flags) {
                    return flags;
                }
            }
        }
        return 0;
    }

    private static int sendOutline(ServerPlayer player, BlockState state, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(EntityType.BLOCK_DISPLAY).toString());
        tag.put("block_state", NbtUtils.writeBlockState(state));
        tag.putBoolean("Glowing", true);
        Entity outline = EntityType.loadEntityRecursive(tag, player.level(), EntitySpawnReason.TRIGGERED, entity -> entity);
        if (outline == null) {
            return -1;
        }
        player.connection.send(new ClientboundAddEntityPacket(outline.getId(), outline.getUUID(), pos.getX(), pos.getY(), pos.getZ(),
                0, 0, outline.getType(), 0, Vec3.ZERO, 0));
        List<SynchedEntityData.DataValue<?>> values = outline.getEntityData().getNonDefaultValues();
        if (values != null) {
            player.connection.send(new ClientboundSetEntityDataPacket(outline.getId(), values));
        }
        return outline.getId();
    }

    private record Reveal(UUID player, ServerLevel level, long until, List<Entity> entities, IntList outlines) {
    }
}
