package io.github.emberbocor.mythbound.core.ability;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Fx;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.ParticleSpec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code mythbound:aura}: every {@code interval} ticks, while {@code condition} holds, {@code actions} run on every
 * entity within {@code radius} of the player that matches {@code targets}; {@code particles} outline the area.
 */
public record AuraAbility(double radius, int interval, TargetFilter targets, List<AbilityAction> actions, List<ParticleSpec> particles,
                          Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<AuraAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.5, 32).fieldOf("radius").forGetter(AuraAbility::radius),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 20).forGetter(AuraAbility::interval),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(AuraAbility::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(AuraAbility::actions),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(AuraAbility::particles),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(AuraAbility::condition)
    ).apply(instance, AuraAbility::new));

    @Override
    public MapCodec<AuraAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        ServerPlayer player = context.player();
        if (player.tickCount % interval != 0 || condition.isPresent() && !condition.get().test(context)) {
            return;
        }
        Fx.ring(player.level(), particles, player.position(), radius);
        for (LivingEntity target : targets.around(player, radius)) {
            AbilityActions.runAll(actions, context.withTarget(target));
        }
    }
}
