package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.MythCodecs;
import java.util.Optional;
import net.minecraft.util.ExtraCodecs;

/** {@code resource}, {@code reduce_cooldown} and {@code shield_cooldown}. */
public final class ResourceActions {
    private ResourceActions() {
    }

    /** Adds {@code amount} (negative removes) to the resource bar of {@code path} (the ability's own by default). */
    public record Resource(float amount, Optional<PathType> path) implements AbilityAction {
        public static final MapCodec<Resource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.FLOAT.fieldOf("amount").forGetter(Resource::amount),
                PathType.CODEC.optionalFieldOf("path").forGetter(Resource::path)
        ).apply(instance, Resource::new));

        @Override
        public MapCodec<Resource> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            AbilityRuntime.addResource(context.player(), path.orElse(context.path()), amount);
        }
    }

    /** Takes {@code ticks} off the cooldown of the active skill in node {@code node} of {@code path}. */
    public record ReduceCooldown(String node, Optional<PathType> path, int ticks) implements AbilityAction {
        public static final MapCodec<ReduceCooldown> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                MythCodecs.KEY.fieldOf("node").forGetter(ReduceCooldown::node),
                PathType.CODEC.optionalFieldOf("path").forGetter(ReduceCooldown::path),
                ExtraCodecs.POSITIVE_INT.fieldOf("ticks").forGetter(ReduceCooldown::ticks)
        ).apply(instance, ReduceCooldown::new));

        @Override
        public MapCodec<ReduceCooldown> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            AbilityRuntime.reduceCooldown(context.player(), path.orElse(context.path()), node, ticks);
        }
    }

    /** Shortens the cooldown of a shield that was just disabled (use with {@code on_shield_disabled}). */
    public record ShieldCooldown(float multiplier) implements AbilityAction {
        public static final MapCodec<ShieldCooldown> CODEC = Codec.floatRange(0, 1).fieldOf("multiplier").xmap(ShieldCooldown::new, ShieldCooldown::multiplier);

        @Override
        public MapCodec<ShieldCooldown> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            AbilityRuntime.scaleShieldCooldown(context.player(), multiplier);
        }
    }
}
