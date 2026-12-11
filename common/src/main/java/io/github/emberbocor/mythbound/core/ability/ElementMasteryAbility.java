package io.github.emberbocor.mythbound.core.ability;

import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityAction;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:element_mastery}: skill damage within {@code window} ticks after using a skill with an
 * {@code element} runs that element's {@code effects} on the victim, and is multiplied by {@code switch_multiplier} when
 * the skill's element differs from the element of the skill used before it.
 */
public record ElementMasteryAbility(float switchMultiplier, int window, Map<String, List<AbilityAction>> effects) implements PassiveAbility {
    public static final MapCodec<ElementMasteryAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 10).optionalFieldOf("switch_multiplier", 1.25f).forGetter(ElementMasteryAbility::switchMultiplier),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("window", 60).forGetter(ElementMasteryAbility::window),
            Codec.unboundedMap(Codec.STRING, AbilityActions.LIST).optionalFieldOf("effects", Map.of()).forGetter(ElementMasteryAbility::effects)
    ).apply(instance, ElementMasteryAbility::new));

    @Override
    public MapCodec<ElementMasteryAbility> codec() {
        return CODEC;
    }
}
