package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code mythbound:burn_duration} (burning ends {@code multiplier} times as fast; 0.5 = twice as fast) and
 * {@code mythbound:freeze_modifier} (powder snow freezes the player {@code multiplier} times as fast).
 */
public record StatusModifierAbility(Kind kind, float multiplier) implements PassiveAbility {
    public static final MapCodec<StatusModifierAbility> BURN_DURATION = Codec.floatRange(0.05f, 1).fieldOf("multiplier")
            .xmap(multiplier -> new StatusModifierAbility(Kind.BURN, multiplier), StatusModifierAbility::multiplier);
    public static final MapCodec<StatusModifierAbility> FREEZE = Codec.floatRange(1, 10).fieldOf("multiplier")
            .xmap(multiplier -> new StatusModifierAbility(Kind.FREEZE, multiplier), StatusModifierAbility::multiplier);

    public enum Kind {
        BURN, FREEZE
    }

    @Override
    public MapCodec<StatusModifierAbility> codec() {
        return kind == Kind.BURN ? BURN_DURATION : FREEZE;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        ServerPlayer player = context.player();
        if (kind == Kind.BURN) {
            int fire = player.getRemainingFireTicks();
            if (fire > 0) {
                player.setRemainingFireTicks(Math.max(0, fire - extra(player, 1 / multiplier - 1)));
            }
        } else if (player.isInPowderSnow && player.canFreeze()) {
            int required = player.getTicksRequiredToFreeze();
            player.setTicksFrozen(Math.min(required, player.getTicksFrozen() + extra(player, multiplier - 1)));
        }
    }

    /** {@code amount} rounded up or down at random, so fractions add up over time. */
    private static int extra(ServerPlayer player, float amount) {
        int whole = (int) amount;
        return whole + (player.getRandom().nextFloat() < amount - whole ? 1 : 0);
    }
}
