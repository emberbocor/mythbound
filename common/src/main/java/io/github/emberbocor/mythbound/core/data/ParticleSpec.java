package io.github.emberbocor.mythbound.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/** A burst of a simple vanilla (or modded) particle around the player. */
public record ParticleSpec(Identifier type, int count, double spread, double speed) {
    public static final com.mojang.serialization.MapCodec<ParticleSpec> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("type").forGetter(ParticleSpec::type),
            ExtraCodecs.intRange(1, 512).optionalFieldOf("count", 10).forGetter(ParticleSpec::count),
            Codec.doubleRange(0, 16).optionalFieldOf("spread", 0.5).forGetter(ParticleSpec::spread),
            Codec.doubleRange(0, 4).optionalFieldOf("speed", 0.0).forGetter(ParticleSpec::speed)
    ).apply(instance, ParticleSpec::new));
    public static final Codec<ParticleSpec> CODEC = MAP_CODEC.codec();
}
