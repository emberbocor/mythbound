package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;
import net.minecraft.util.ExtraCodecs;

/** {@code mythbound:resource_regen}: {@code amount} more of the path's resource every {@code interval} ticks while {@code condition} holds. */
public record ResourceRegenAbility(float amount, int interval, Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<ResourceRegenAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.fieldOf("amount").forGetter(ResourceRegenAbility::amount),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 20).forGetter(ResourceRegenAbility::interval),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(ResourceRegenAbility::condition)
    ).apply(instance, ResourceRegenAbility::new));

    @Override
    public MapCodec<ResourceRegenAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (context.level().getGameTime() % interval == 0 && (condition.isEmpty() || condition.get().test(context))) {
            AbilityRuntime.addResource(context.player(), context.path(), amount);
        }
    }
}
