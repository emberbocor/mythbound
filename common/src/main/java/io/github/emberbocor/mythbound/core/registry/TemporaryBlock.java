package io.github.emberbocor.mythbound.core.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block placed by a skill that removes itself on its scheduled tick. The tick is saved with the chunk, so the block
 * also disappears after an unload or a restart. No item, no loot, never pushed by pistons.
 */
public class TemporaryBlock extends Block {
    public TemporaryBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
    }
}
