package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityState;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.AbilityTriggers;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:trigger}: runs {@code actions} when the event {@code on} happens and {@code condition} holds, with
 * {@code chance} (0-1) and at most once per {@code cooldown} ticks. {@code on_low_health} fires when health drops below
 * {@code threshold} (a fraction of max health) and again only after it went back above; {@code on_nearby_death} only
 * for deaths within {@code radius} blocks.
 */
public record TriggerAbility(Identifier on, float threshold, int cooldown, float chance, Optional<AbilityCondition> condition,
                             List<AbilityAction> actions, double radius) implements PassiveAbility {
    public static final MapCodec<TriggerAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            AbilityTriggers.CODEC.fieldOf("on").forGetter(TriggerAbility::on),
            Codec.floatRange(0, 1).optionalFieldOf("threshold", 0.3f).forGetter(TriggerAbility::threshold),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cooldown", 0).forGetter(TriggerAbility::cooldown),
            Codec.floatRange(0, 1).optionalFieldOf("chance", 1f).forGetter(TriggerAbility::chance),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(TriggerAbility::condition),
            AbilityActions.LIST.fieldOf("actions").forGetter(TriggerAbility::actions),
            Codec.doubleRange(1, 32).optionalFieldOf("radius", 16.0).forGetter(TriggerAbility::radius)
    ).apply(instance, TriggerAbility::new));

    @Override
    public MapCodec<TriggerAbility> codec() {
        return CODEC;
    }

    @Override
    public void onTrigger(String key, Identifier trigger, AbilityContext context) {
        if (trigger.equals(on) && !on.equals(AbilityTriggers.ON_LOW_HEALTH) && (!on.equals(AbilityTriggers.ON_NEARBY_DEATH)
                || context.target() != null && context.target().distanceTo(context.player()) <= radius)) {
            run(key, context);
        }
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (!on.equals(AbilityTriggers.ON_LOW_HEALTH)) {
            return;
        }
        AbilityState state = AbilityRuntime.state(context.player());
        boolean low = context.player().getHealth() / context.player().getMaxHealth() < threshold;
        if (!low) {
            state.lowHealthArmed.put(key, true);
        } else if (state.lowHealthArmed.getOrDefault(key, true) && run(key, context)) {
            state.lowHealthArmed.put(key, false);
        }
    }

    private boolean run(String key, AbilityContext context) {
        AbilityState state = AbilityRuntime.state(context.player());
        long time = context.level().getGameTime();
        if (state.triggerCooldowns.getOrDefault(key, Long.MIN_VALUE) > time
                || condition.isPresent() && !condition.get().test(context)
                || chance < 1 && context.player().getRandom().nextFloat() >= chance) {
            return false;
        }
        if (cooldown > 0) {
            state.triggerCooldowns.put(key, time + cooldown);
        }
        AbilityActions.runAll(actions, context);
        return true;
    }
}
