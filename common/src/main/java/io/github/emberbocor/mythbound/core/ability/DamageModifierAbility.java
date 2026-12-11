package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.action.CombatActions;
import io.github.emberbocor.mythbound.core.ability.condition.StateConditions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Optional;

/**
 * {@code mythbound:damage_modifier}: damage dealt ({@code outgoing}) or taken ({@code incoming}) becomes
 * {@code amount * (multiplier + missing_health_bonus * missing health fraction + distance bonus + moon bonus) + flat},
 * while {@code condition} holds and with {@code chance} (0-1; a multiplier of 0 with a chance makes an evasion). The
 * distance bonus is {@code distance_bonus} per block between the player and the other entity, up to
 * {@code max_distance_bonus}; {@code moon} adds {@code full} at full moon and {@code new} at new moon, graded between.
 */
public record DamageModifierAbility(CombatActions.Direction direction, float multiplier, float flat, float missingHealthBonus,
                                    Optional<AbilityCondition> condition, float chance, float distanceBonus, float maxDistanceBonus,
                                    Optional<MoonBonus> moon) implements PassiveAbility {
    public static final MapCodec<DamageModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            CombatActions.Direction.CODEC.fieldOf("direction").forGetter(DamageModifierAbility::direction),
            Codec.floatRange(0, 100).optionalFieldOf("multiplier", 1f).forGetter(DamageModifierAbility::multiplier),
            Codec.floatRange(-1000, 1000).optionalFieldOf("flat", 0f).forGetter(DamageModifierAbility::flat),
            Codec.floatRange(-10, 10).optionalFieldOf("missing_health_bonus", 0f).forGetter(DamageModifierAbility::missingHealthBonus),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(DamageModifierAbility::condition),
            Codec.floatRange(0, 1).optionalFieldOf("chance", 1f).forGetter(DamageModifierAbility::chance),
            Codec.floatRange(-10, 10).optionalFieldOf("distance_bonus", 0f).forGetter(DamageModifierAbility::distanceBonus),
            Codec.floatRange(0, 100).optionalFieldOf("max_distance_bonus", 1f).forGetter(DamageModifierAbility::maxDistanceBonus),
            MoonBonus.CODEC.optionalFieldOf("moon").forGetter(DamageModifierAbility::moon)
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
        if (condition.isPresent() && !condition.get().test(context)
                || chance < 1 && context.player().getRandom().nextFloat() >= chance) {
            return amount;
        }
        float missing = 1 - context.player().getHealth() / context.player().getMaxHealth();
        float distance = context.target() == null ? 0 : Math.min(maxDistanceBonus, distanceBonus * context.target().distanceTo(context.player()));
        float lunar = moon.map(bonus -> bonus.at(StateConditions.MoonPhaseIs.distanceFromFull(context))).orElse(0f);
        return Math.max(0, amount * (multiplier + missingHealthBonus * missing + distance + lunar) + flat);
    }

    /** {@code full} at full moon, {@code new} at new moon, linear between (by phases away from full moon). */
    public record MoonBonus(float full, float newMoon) {
        public static final Codec<MoonBonus> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(-10, 10).fieldOf("full").forGetter(MoonBonus::full),
                Codec.floatRange(-10, 10).fieldOf("new").forGetter(MoonBonus::newMoon)
        ).apply(instance, MoonBonus::new));

        float at(int phasesFromFull) {
            return full + (newMoon - full) * phasesFromFull / 4F;
        }
    }
}
