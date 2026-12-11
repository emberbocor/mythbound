package io.github.emberbocor.mythbound.core.ability;

import java.util.List;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:temporary_ability}: gives the player the passive {@code abilities} for {@code duration} ticks (using
 * it again restarts the time) and runs {@code actions} on the player. Only passives that react while active work here
 * (triggers, auras, damage modifiers, ticking types); attribute and effect passives belong in {@code self_buff}
 * actions instead.
 */
public record TemporaryAbilitySkill(int duration, List<PassiveAbility> abilities, List<AbilityAction> actions) implements ActiveSkill {
    public static final MapCodec<TemporaryAbilitySkill> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.POSITIVE_INT.fieldOf("duration").forGetter(TemporaryAbilitySkill::duration),
            AbilityTypes.PASSIVE.codec().listOf().fieldOf("abilities").forGetter(TemporaryAbilitySkill::abilities),
            AbilityActions.LIST.optionalFieldOf("actions", List.of()).forGetter(TemporaryAbilitySkill::actions)
    ).apply(instance, TemporaryAbilitySkill::new));

    @Override
    public MapCodec<TemporaryAbilitySkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        AbilityRuntime.addTemporary(context.player(), context.path(), context.node(), abilities, duration);
        AbilityActions.runAll(actions, context.ability());
        return true;
    }
}
