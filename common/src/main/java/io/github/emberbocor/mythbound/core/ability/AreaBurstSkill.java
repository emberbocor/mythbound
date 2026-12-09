package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code mythbound:area_burst}: {@code actions} run once on every entity within {@code radius} that matches
 * {@code targets}; {@code self_actions} run once on the player.
 */
public record AreaBurstSkill(double radius, TargetFilter targets, List<AbilityAction> actions, List<AbilityAction> selfActions) implements ActiveSkill {
    public static final MapCodec<AreaBurstSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 32).fieldOf("radius").forGetter(AreaBurstSkill::radius),
            TargetFilter.CODEC.fieldOf("targets").forGetter(AreaBurstSkill::targets),
            AbilityActions.LIST.fieldOf("actions").forGetter(AreaBurstSkill::actions),
            AbilityActions.LIST.optionalFieldOf("self_actions", List.of()).forGetter(AreaBurstSkill::selfActions)
    ).apply(instance, AreaBurstSkill::new));

    @Override
    public MapCodec<AreaBurstSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        AbilityContext base = context.ability();
        for (LivingEntity target : targets.around(context.player(), radius)) {
            AbilityActions.runAll(actions, base.withTarget(target));
        }
        AbilityActions.runAll(selfActions, base.withTarget(context.player()));
        return true;
    }
}
