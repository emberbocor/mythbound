package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PassiveContext;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** {@code mythbound:attribute}: an attribute modifier while active (negative amounts make a weakness). */
public record AttributeAbility(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) implements PassiveAbility {
    public static final MapCodec<AttributeAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(AttributeAbility::attribute),
            Codec.DOUBLE.fieldOf("amount").forGetter(AttributeAbility::amount),
            AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE).forGetter(AttributeAbility::operation)
    ).apply(instance, AttributeAbility::new));

    @Override
    public MapCodec<AttributeAbility> codec() {
        return CODEC;
    }

    @Override
    public void collect(PassiveContext context) {
        context.attribute(attribute, amount, operation);
    }
}
