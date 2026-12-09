package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.List;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:damage_redirect}: for {@code duration} ticks, {@code fraction} of the damage allies within
 * {@code radius} take is taken by the player instead. {@code actions} run on the player when the skill is used.
 */
public record DamageRedirectSkill(double radius, float fraction, int duration, List<AbilityAction> actions) implements ActiveSkill {
    public static final MapCodec<DamageRedirectSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 32).fieldOf("radius").forGetter(DamageRedirectSkill::radius),
            Codec.floatRange(0, 1).fieldOf("fraction").forGetter(DamageRedirectSkill::fraction),
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(DamageRedirectSkill::duration),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(DamageRedirectSkill::actions)
    ).apply(instance, DamageRedirectSkill::new));

    @Override
    public MapCodec<DamageRedirectSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        AbilityRuntime.redirect(context.player(), radius, fraction, duration);
        AbilityActions.runAll(actions, context.ability().withTarget(context.player()));
        return true;
    }
}
