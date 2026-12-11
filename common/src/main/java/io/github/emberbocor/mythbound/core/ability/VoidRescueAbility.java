package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * {@code mythbound:void_rescue}: falling out of the world takes the player back to the last safe ground they stood on,
 * with the health they had, at most once per {@code cooldown} ticks.
 */
public record VoidRescueAbility(int cooldown) implements PassiveAbility {
    public static final MapCodec<VoidRescueAbility> CODEC = ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cooldown", 2400)
            .xmap(VoidRescueAbility::new, VoidRescueAbility::cooldown);

    @Override
    public MapCodec<VoidRescueAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        AbilityRuntime.rememberSafeGround(context.player());
    }

    @Override
    public float modifyIncomingDamage(AbilityContext context, float amount) {
        if (context.source() != null && context.source().is(DamageTypes.FELL_OUT_OF_WORLD)
                && AbilityRuntime.rescueFromVoid(context.player(), context.path().getSerializedName() + ":void_rescue", cooldown)) {
            return 0;
        }
        return amount;
    }
}
