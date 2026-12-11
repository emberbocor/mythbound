package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * {@code mythbound:swim_speed}: swimming speed times {@code multiplier}. Uses the loader's swim speed attribute where
 * there is one (NeoForge, Forge), otherwise the speed is scaled directly (Fabric).
 */
public record SwimSpeedAbility(double multiplier) implements PassiveAbility {
    public static final MapCodec<SwimSpeedAbility> CODEC = Codec.doubleRange(0, 10).fieldOf("multiplier")
            .xmap(SwimSpeedAbility::new, SwimSpeedAbility::multiplier);

    @Override
    public MapCodec<SwimSpeedAbility> codec() {
        return CODEC;
    }

    @Override
    public void collect(PassiveContext context) {
        Services.PLATFORM.swimSpeedAttribute().ifPresent(attribute ->
                context.attribute(attribute, multiplier - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @Override
    public double swimSpeedMultiplier() {
        return multiplier;
    }
}
