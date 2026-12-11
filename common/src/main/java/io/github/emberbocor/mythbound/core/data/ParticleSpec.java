package io.github.emberbocor.mythbound.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * A burst of a vanilla (or modded) particle around the player. Simple particles need only {@code type};
 * {@code minecraft:dragon_breath} takes {@code power} and {@code minecraft:dust} takes {@code color}.
 */
public record ParticleSpec(Identifier type, int count, double spread, double speed, float power, int color) {
    public static final com.mojang.serialization.MapCodec<ParticleSpec> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("type").forGetter(ParticleSpec::type),
            ExtraCodecs.intRange(1, 512).optionalFieldOf("count", 10).forGetter(ParticleSpec::count),
            Codec.doubleRange(0, 16).optionalFieldOf("spread", 0.5).forGetter(ParticleSpec::spread),
            Codec.doubleRange(0, 4).optionalFieldOf("speed", 0.0).forGetter(ParticleSpec::speed),
            Codec.floatRange(0, 10).optionalFieldOf("power", 1f).forGetter(ParticleSpec::power),
            MythCodecs.HEX_COLOR.optionalFieldOf("color", 0xFFFFFFFF).forGetter(ParticleSpec::color)
    ).apply(instance, ParticleSpec::new));
    public static final Codec<ParticleSpec> CODEC = MAP_CODEC.codec();

    /** The particle to send, or {@code null} for a type that needs options this spec cannot give. */
    @Nullable
    public ParticleOptions options() {
        var particle = BuiltInRegistries.PARTICLE_TYPE.getValue(type);
        if (particle instanceof SimpleParticleType simple) {
            return simple;
        }
        if (particle == ParticleTypes.DRAGON_BREATH) {
            return PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, power);
        }
        if (particle == ParticleTypes.DUST) {
            return new DustParticleOptions(color, 1.0F);
        }
        return null;
    }
}
