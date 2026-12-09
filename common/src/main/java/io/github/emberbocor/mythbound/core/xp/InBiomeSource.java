package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.biome.Biome;

/** {@code mythbound:in_biome}: {@code xp} every {@code interval} ticks spent in a matching biome. */
public record InBiomeSource(IdOrTagList<Biome> biomes, int xp, int interval) implements XpSource {
    public static final MapCodec<InBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.BIOME).fieldOf("biomes").forGetter(InBiomeSource::biomes),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(InBiomeSource::xp),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 1200).forGetter(InBiomeSource::interval)
    ).apply(instance, InBiomeSource::new));

    @Override
    public MapCodec<InBiomeSource> codec() {
        return CODEC;
    }

    @Override
    public int onTick(ServerPlayer player, long gameTime) {
        return gameTime % interval == 0 && biomes.matches(player.level().getBiome(player.blockPosition())) ? xp : 0;
    }
}
