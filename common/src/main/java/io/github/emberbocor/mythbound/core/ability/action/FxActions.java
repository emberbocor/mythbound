package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/** {@code particles} and {@code sound}, seen and heard by every nearby player. */
public final class FxActions {
    private FxActions() {
    }

    public record Particles(ParticleSpec particle, ActionTarget at) implements AbilityAction {
        public static final MapCodec<Particles> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ParticleSpec.CODEC.fieldOf("particle").forGetter(Particles::particle),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.SELF).forGetter(Particles::at)
        ).apply(instance, Particles::new));

        @Override
        public MapCodec<Particles> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity entity = at.entity(context);
            if (entity != null) {
                Fx.particles(context.level(), particle, entity.getX(), entity.getY() + entity.getBbHeight() * 0.5, entity.getZ());
            }
        }
    }

    public record Sound(Identifier sound, float volume, float pitch, ActionTarget at) implements AbilityAction {
        public static final MapCodec<Sound> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Identifier.CODEC.fieldOf("sound").forGetter(Sound::sound),
                Codec.floatRange(0, 10).optionalFieldOf("volume", 1f).forGetter(Sound::volume),
                Codec.floatRange(0.1f, 4).optionalFieldOf("pitch", 1f).forGetter(Sound::pitch),
                ActionTarget.CODEC.optionalFieldOf("at", ActionTarget.SELF).forGetter(Sound::at)
        ).apply(instance, Sound::new));

        @Override
        public MapCodec<Sound> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            Entity entity = at.entity(context);
            if (entity != null) {
                Fx.sound(context.level(), sound, entity.position(), volume, pitch);
            }
        }
    }
}
