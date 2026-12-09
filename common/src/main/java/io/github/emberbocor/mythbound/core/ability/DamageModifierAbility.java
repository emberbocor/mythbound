package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.action.CombatActions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;

/**
 * {@code mythbound:damage_modifier}: damage dealt ({@code outgoing}) or taken ({@code incoming}) becomes
 * {@code amount * (multiplier + missing_health_bonus * missing health fraction) + flat}, while {@code condition} holds.
 */
public record DamageModifierAbility(CombatActions.Direction direction, float multiplier, float flat, float missingHealthBonus,
                                    Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<DamageModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            CombatActions.Direction.CODEC.fieldOf("direction").forGetter(DamageModifierAbility::direction),
            Codec.floatRange(0, 100).optionalFieldOf("multiplier", 1f).forGetter(DamageModifierAbility::multiplier),
            Codec.floatRange(-1000, 1000).optionalFieldOf("flat", 0f).forGetter(DamageModifierAbility::flat),
            Codec.floatRange(-10, 10).optionalFieldOf("missing_health_bonus", 0f).forGetter(DamageModifierAbility::missingHealthBonus),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(DamageModifierAbility::condition)
    ).apply(instance, DamageModifierAbility::new));

    @Override
    public MapCodec<DamageModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public float modifyOutgoingDamage(AbilityContext context, float amount) {
        return direction == CombatActions.Direction.OUTGOING ? apply(context, amount) : amount;
    }

    @Override
    public float modifyIncomingDamage(AbilityContext context, float amount) {
        return direction == CombatActions.Direction.INCOMING ? apply(context, amount) : amount;
    }

    private float apply(AbilityContext context, float amount) {
        if (condition.isPresent() && !condition.get().test(context)) {
            return amount;
        }
        float missing = 1 - context.player().getHealth() / context.player().getMaxHealth();
        return Math.max(0, amount * (multiplier + missingHealthBonus * missing) + flat);
    }
}
