package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import java.util.List;

/** {@code mythbound:self_buff}: {@code actions} on the player (heal, mob effects, absorption, ...). */
public record SelfBuffSkill(List<AbilityAction> actions) implements ActiveSkill {
    public static final MapCodec<SelfBuffSkill> CODEC = AbilityActions.LIST.fieldOf("actions").xmap(SelfBuffSkill::new, SelfBuffSkill::actions);

    @Override
    public MapCodec<SelfBuffSkill> codec() {
        return CODEC;
    }

    @Override
    public boolean activate(Context context) {
        AbilityActions.runAll(actions, context.ability().withTarget(context.player()));
        return true;
    }
}
