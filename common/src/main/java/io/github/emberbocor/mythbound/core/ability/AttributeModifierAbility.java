package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * {@code mythbound:attribute_modifier}: an attribute modifier while active (negative amounts make a weakness), only
 * while {@code condition} holds when one is given. Any attribute works, also those of mods.
 */
public record AttributeModifierAbility(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation,
                                       Optional<AbilityCondition> condition) implements PassiveAbility {
    public static final MapCodec<AttributeModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(AttributeModifierAbility::attribute),
            Codec.DOUBLE.fieldOf("amount").forGetter(AttributeModifierAbility::amount),
            AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE).forGetter(AttributeModifierAbility::operation),
            AbilityConditions.CODEC.optionalFieldOf("condition").forGetter(AttributeModifierAbility::condition)
    ).apply(instance, AttributeModifierAbility::new));

    @Override
    public MapCodec<AttributeModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public void collect(PassiveContext context) {
        context.attribute(attribute, amount, operation, condition);
    }
}
