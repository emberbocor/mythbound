package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.action.FlowActions;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;

/**
 * {@code mythbound:target}: {@code actions} on the entity the player looks at within {@code range} that matches
 * {@code targets}; {@code delayed} actions run on it later if it is still alive.
 */
public record TargetSkill(double range, TargetFilter targets, List<AbilityAction> actions, Optional<FlowActions.Delayed> delayed) implements ActiveSkill {
    public static final MapCodec<TargetSkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1, 64).optionalFieldOf("range", 24.0).forGetter(TargetSkill::range),
            TargetFilter.CODEC.optionalFieldOf("targets", TargetFilter.ENEMIES).forGetter(TargetSkill::targets),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(TargetSkill::actions),
            FlowActions.Delayed.CODEC.codec().optionalFieldOf("delayed").forGetter(TargetSkill::delayed)
    ).apply(instance, TargetSkill::new));

    @Override
    public MapCodec<TargetSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        LivingEntity target = Aim.entity(context.player(), range, targets);
        if (target == null) {
            return false;
        }
        AbilityActions.runAll(actions, context.ability().withTarget(target));
        delayed.ifPresent(delay -> delay.run(context.ability().withTarget(target)));
        return true;
    }
}
