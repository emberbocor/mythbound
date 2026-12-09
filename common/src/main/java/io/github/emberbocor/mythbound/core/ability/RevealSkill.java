package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Reveals;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;

/**
 * {@code mythbound:reveal}: for {@code duration} ticks, living entities within {@code radius} matching {@code entities}
 * (all but players when omitted) glow, and blocks within {@code block_radius} matching {@code blocks} are outlined (up
 * to {@code max_blocks}). Only the player who used it sees this.
 */
public record RevealSkill(double radius, int duration, Optional<IdOrTagList<EntityType<?>>> entities,
                          Optional<IdOrTagList<Block>> blocks, int blockRadius, int maxBlocks) implements ActiveSkill {
    public static final MapCodec<RevealSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 64).optionalFieldOf("radius", 16.0).forGetter(RevealSkill::radius),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(RevealSkill::duration),
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities").forGetter(RevealSkill::entities),
            IdOrTagList.codec(Registries.BLOCK).optionalFieldOf("blocks").forGetter(RevealSkill::blocks),
            ExtraCodecs.intRange(1, 16).optionalFieldOf("block_radius", 8).forGetter(RevealSkill::blockRadius),
            ExtraCodecs.intRange(1, 256).optionalFieldOf("max_blocks", 64).forGetter(RevealSkill::maxBlocks)
    ).apply(instance, RevealSkill::new));

    @Override
    public MapCodec<RevealSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        return Reveals.start(context.player(), this);
    }
}
