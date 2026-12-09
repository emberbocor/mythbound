package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code mythbound:mine_block}: XP for mining matching blocks; each entry has its own {@code xp}, so rare ores can be worth
 * more. The loaders only report blocks that drop their items (not in creative, not with the wrong tool).
 */
public record MineBlockSource(IdOrTagList<Block> blocks, int xp) implements XpSource {
    public static final MapCodec<MineBlockSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.BLOCK).optionalFieldOf("blocks", IdOrTagList.any(Registries.BLOCK)).forGetter(MineBlockSource::blocks),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(MineBlockSource::xp)
    ).apply(instance, MineBlockSource::new));

    @Override
    public MapCodec<MineBlockSource> codec() {
        return CODEC;
    }

    @Override
    public int onBlockBroken(ServerPlayer player, BlockState state) {
        return blocks.matches(state.typeHolder()) ? xp : 0;
    }
}
