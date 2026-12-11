package io.github.emberbocor.mythbound.core.ability;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:death_prevention}: damage that would kill the player leaves them at {@code health} instead and runs
 * {@code actions}, at most once per {@code cooldown} ticks. A Totem of Undying in hand is used first; damage that
 * bypasses invulnerability (such as {@code /kill}) is never prevented.
 */
public record DeathPreventionAbility(float health, int cooldown, List<AbilityAction> actions) implements PassiveAbility {
    public static final MapCodec<DeathPreventionAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0.5f, 1000).optionalFieldOf("health", 1f).forGetter(DeathPreventionAbility::health),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("cooldown").forGetter(DeathPreventionAbility::cooldown),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(DeathPreventionAbility::actions)
    ).apply(instance, DeathPreventionAbility::new));

    @Override
    public MapCodec<DeathPreventionAbility> codec() {
        return CODEC;
    }
}
