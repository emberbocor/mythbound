package io.github.emberbocor.mythbound.core.ability.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.data.MythCodecs;
import io.github.emberbocor.mythbound.Mythbound;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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

    /**
     * Turns up to {@code max} of the path's resource into absorption: one heart (2 points) per {@code per_heart}
     * spent, lasting {@code duration} ticks.
     */
    public record AbsorbResource(float max, float perHeart, int duration) implements AbilityAction {
        public static final MapCodec<AbsorbResource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.floatRange(0, 10000).fieldOf("max").forGetter(AbsorbResource::max),
                Codec.floatRange(0.01f, 10000).optionalFieldOf("per_heart", 10f).forGetter(AbsorbResource::perHeart),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("duration", 200).forGetter(AbsorbResource::duration)
        ).apply(instance, AbsorbResource::new));

        @Override
        public MapCodec<AbsorbResource> codec() {
            return CODEC;
        }

        @Override
        public void run(AbilityContext context) {
            ServerPlayer player = context.player();
            float spent = Math.min(max, AbilityRuntime.resource(player, context.path()));
            float points = spent / perHeart * 2;
            if (points <= 0) {
                return;
            }
            AbilityRuntime.addResource(player, context.path(), -spent);
            AbilityRuntime.addTimedAttribute(player, Attributes.MAX_ABSORPTION,
                    new AttributeModifier(Mythbound.id("absorb_resource"), points, AttributeModifier.Operation.ADD_VALUE), duration);
            player.setAbsorptionAmount(player.getAbsorptionAmount() + points);
        }
    }
}
