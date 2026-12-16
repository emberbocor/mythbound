package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;

/**
 * {@code mythbound:glide}: spends the whole resource bar of the skill's path (at least {@code min_fraction} of it),
 * launches the player up by up to {@code launch} (scaled by the fraction spent), then lets them glide like with an
 * elytra, without the item, until they land or touch water. Fireworks boost as usual. The skill cooldown starts when
 * the glide ends. Launch mode requires Natural Wings.
 */
public record GlideSkill(float minFraction, double launch, Mode mode) implements ActiveSkill {
    public static final MapCodec<GlideSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 1).optionalFieldOf("min_fraction", 0.25f).forGetter(GlideSkill::minFraction),
            Codec.doubleRange(0, 5).optionalFieldOf("launch", 1.6).forGetter(GlideSkill::launch),
            StringRepresentable.fromEnum(Mode::values).optionalFieldOf("mode", Mode.LEGACY).forGetter(GlideSkill::mode)
    ).apply(instance, GlideSkill::new));

    public enum Mode implements StringRepresentable {
        LEGACY, LAUNCH;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    @Override
    public MapCodec<GlideSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        ServerPlayer player = context.player();
        float fraction = AbilityRuntime.resourceFraction(player, context.path());
        if (fraction < minFraction || fraction <= 0 || player.isInWater() || player.isPassenger() || AbilityRuntime.isGliding(player)) {
            return false;
        }
        if (mode == Mode.LAUNCH && !AbilityRuntime.state(player).flight.canLaunch(player)) {
            return false;
        }
        AbilityRuntime.addResource(player, context.path(), -Float.MAX_VALUE);
        player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1).add(0, launch * fraction, 0));
        player.hurtMarked = true;
        if (mode == Mode.LEGACY) {
            AbilityRuntime.startGlide(player, context.path(), context.node());
        }
        return true;
    }
}
