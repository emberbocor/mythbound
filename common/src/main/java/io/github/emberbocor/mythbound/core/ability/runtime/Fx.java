package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Vanilla particles and sounds sent to every nearby player. */
public final class Fx {
    private Fx() {
    }

    public static void particles(ServerLevel level, ParticleSpec particle, double x, double y, double z) {
        if (BuiltInRegistries.PARTICLE_TYPE.getValue(particle.type()) instanceof SimpleParticleType type) {
            level.sendParticles(type, x, y, z, particle.count(), particle.spread(), particle.spread(), particle.spread(), particle.speed());
        }
    }

    public static void particles(ServerLevel level, List<ParticleSpec> particles, double x, double y, double z) {
        for (ParticleSpec particle : particles) {
            particles(level, particle, x, y, z);
        }
    }

    /** Particles spread on a ring of {@code radius} around the point. */
    public static void ring(ServerLevel level, List<ParticleSpec> particles, Vec3 center, double radius) {
        for (ParticleSpec particle : particles) {
            if (BuiltInRegistries.PARTICLE_TYPE.getValue(particle.type()) instanceof SimpleParticleType type) {
                int points = Math.max(8, (int) (radius * 6));
                for (int i = 0; i < points; i++) {
                    double angle = Math.PI * 2 * i / points;
                    level.sendParticles(type, center.x + Math.cos(angle) * radius, center.y + 0.1, center.z + Math.sin(angle) * radius,
                            1, 0, 0, 0, particle.speed());
                }
            }
        }
    }

    /** One particle of each kind every {@code step} blocks from {@code from} to {@code to}. */
    public static void line(ServerLevel level, List<ParticleSpec> particles, Vec3 from, Vec3 to, double step) {
        double length = from.distanceTo(to);
        for (ParticleSpec particle : particles) {
            if (BuiltInRegistries.PARTICLE_TYPE.getValue(particle.type()) instanceof SimpleParticleType type) {
                for (double d = 0; d <= length; d += step) {
                    Vec3 at = from.lerp(to, length == 0 ? 0 : d / length);
                    level.sendParticles(type, at.x, at.y, at.z, 1, particle.spread() * 0.1, particle.spread() * 0.1, particle.spread() * 0.1, particle.speed());
                }
            }
        }
    }

    public static void sound(ServerLevel level, Identifier sound, Vec3 at, float volume, float pitch) {
        SoundEvent event = BuiltInRegistries.SOUND_EVENT.getValue(sound);
        level.playSound(null, at.x, at.y, at.z, event != null ? event : SoundEvent.createVariableRangeEvent(sound), SoundSource.PLAYERS, volume, pitch);
    }
}
