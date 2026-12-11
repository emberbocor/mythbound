package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:place_blocks}: a wall of {@code block} {@code width} wide and {@code height} high, {@code distance}
 * blocks in front of the player and across their view, for {@code duration} ticks. Blocks only go into air (and,
 * for blocks with a collision shape, where no entity stands), so nothing is ever replaced or broken. Meant for
 * blocks that remove themselves on a scheduled tick, such as {@code mythbound:thornwall} and
 * {@code mythbound:earthen_wall}.
 */
public record PlaceBlocksSkill(Block block, int width, int height, int distance, int duration) implements ActiveSkill {
    public static final MapCodec<PlaceBlocksSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(PlaceBlocksSkill::block),
            ExtraCodecs.intRange(1, 9).optionalFieldOf("width", 3).forGetter(PlaceBlocksSkill::width),
            ExtraCodecs.intRange(1, 5).optionalFieldOf("height", 2).forGetter(PlaceBlocksSkill::height),
            ExtraCodecs.intRange(1, 8).optionalFieldOf("distance", 2).forGetter(PlaceBlocksSkill::distance),
            ExtraCodecs.intRange(1, 6000).optionalFieldOf("duration", 200).forGetter(PlaceBlocksSkill::duration)
    ).apply(instance, PlaceBlocksSkill::new));

    @Override
    public MapCodec<PlaceBlocksSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        ServerLevel level = context.level();
        Vec3 forward = Aim.forward(player);
        if (forward.lengthSqr() == 0) {
            return false;
        }
        Vec3 center = player.position().add(forward.scale(distance));
        Vec3 across = new Vec3(-forward.z, 0, forward.x);
        BlockState state = block.defaultBlockState();
        int placed = 0;
        for (int w = 0; w < width; w++) {
            Vec3 column = center.add(across.scale(w - (width - 1) / 2.0));
            for (int h = 0; h < height; h++) {
                BlockPos pos = BlockPos.containing(column.x, player.getY() + h, column.z);
                if (level.getBlockState(pos).isAir() && (state.getCollisionShape(level, pos).isEmpty()
                        || level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) && level.setBlock(pos, state, Block.UPDATE_ALL)) {
                    level.scheduleTick(pos, block, duration);
                    placed++;
                }
            }
        }
        return placed > 0;
    }
}
