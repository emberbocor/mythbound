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
 * {@code mythbound:weapon_imbue}: for {@code duration} ticks, or until {@code hits} melee hits landed (0 = no limit),
 * melee damage is multiplied by {@code damage_multiplier} and {@code on_hit} actions run on the victim; with
 * {@code force_critical} those hits are always critical hits. {@code actions} run on the player when the skill is used
 * (for example a side effect).
 */
public record WeaponImbueSkill(int duration, int hits, float damageMultiplier, List<AbilityAction> onHit,
                               List<AbilityAction> actions, boolean forceCritical) implements ActiveSkill {
    public static final MapCodec<WeaponImbueSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(WeaponImbueSkill::duration),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("hits", 0).forGetter(WeaponImbueSkill::hits),
            Codec.floatRange(0, 100).optionalFieldOf("damage_multiplier", 1f).forGetter(WeaponImbueSkill::damageMultiplier),
            AbilityActions.LIST.optionalFieldOf("on_hit", List.of()).forGetter(WeaponImbueSkill::onHit),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(WeaponImbueSkill::actions),
            Codec.BOOL.optionalFieldOf("force_critical", false).forGetter(WeaponImbueSkill::forceCritical)
    ).apply(instance, WeaponImbueSkill::new));

    @Override
    public MapCodec<WeaponImbueSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        AbilityRuntime.imbue(context.player(), context.path(), context.node(), this);
        AbilityActions.runAll(actions, context.ability().withTarget(context.player()));
        return true;
    }
}
