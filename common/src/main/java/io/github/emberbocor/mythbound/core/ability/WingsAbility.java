package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * {@code mythbound:wings}: legacy mode grants gliding, thrust mode requires Natural Wings. Holding
 * forward while looking up flies higher: full {@code thrust} between {@code climb_min_pitch} and
 * {@code climb_max_pitch} degrees, less and less up to {@code stall_pitch}, and above it the player stalls (speed times
 * {@code stall_drag} every tick). Climbing costs {@code cost_per_second} of the path's resource; gliding is free, and
 * with the resource empty the player can only glide. The client moves the player, the server pays the cost.
 */
public record WingsAbility(float climbMinPitch, float climbMaxPitch, float stallPitch, double thrust, double stallDrag,
                           float costPerSecond, Mode mode) implements PassiveAbility {
    public static final MapCodec<WingsAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 90).optionalFieldOf("climb_min_pitch", 10f).forGetter(WingsAbility::climbMinPitch),
            Codec.floatRange(0, 90).optionalFieldOf("climb_max_pitch", 40f).forGetter(WingsAbility::climbMaxPitch),
            Codec.floatRange(0, 90).optionalFieldOf("stall_pitch", 60f).forGetter(WingsAbility::stallPitch),
            Codec.doubleRange(0, 1).optionalFieldOf("thrust", 0.06).forGetter(WingsAbility::thrust),
            Codec.doubleRange(0, 1).optionalFieldOf("stall_drag", 0.9).forGetter(WingsAbility::stallDrag),
            Codec.floatRange(0, 1000).optionalFieldOf("cost_per_second", 4f).forGetter(WingsAbility::costPerSecond),
            StringRepresentable.fromEnum(Mode::values).optionalFieldOf("mode", Mode.LEGACY).forGetter(WingsAbility::mode)
    ).apply(instance, WingsAbility::new));

    public enum Mode implements StringRepresentable {
        LEGACY, THRUST;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Override
    public MapCodec<WingsAbility> codec() {
        return CODEC;
    }

    /** How strong the climb is at {@code pitch} degrees above the horizon: 0-1, or -1 for a stall. */
    public double climbFactor(float pitch) {
        if (pitch >= stallPitch) {
            return -1;
        }
        if (pitch < climbMinPitch) {
            return 0;
        }
        if (pitch <= climbMaxPitch) {
            return 1;
        }
        return 1 - (pitch - climbMaxPitch) / Math.max(1, stallPitch - climbMaxPitch);
    }

    /** The climb factor for {@code player} this tick: forward held while gliding, 0 otherwise. */
    public double climbFactor(Player player, boolean forward) {
        return player.isFallFlying() && forward ? climbFactor(-player.getXRot()) : 0;
    }

    /** Applies the climb or stall to the player's motion; called on the side that moves the player (the client). */
    public void move(Player player, boolean forward, boolean hasResource) {
        double factor = climbFactor(player, forward);
        if (factor < 0) {
            player.setDeltaMovement(player.getDeltaMovement().scale(stallDrag));
        } else if (factor > 0 && hasResource) {
            Vec3 look = player.getLookAngle();
            player.setDeltaMovement(player.getDeltaMovement().add(look.scale(thrust * factor)));
        }
    }

    public void pay(ServerPlayer player, PathType path) {
        if (costPerSecond > 0 && climbFactor(player, player.getLastClientInput().forward()) > 0) {
            AbilityRuntime.addResource(player, path, -costPerSecond / 20);
        }
    }
}
