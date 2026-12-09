package io.github.emberbocor.mythbound.core.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

public record ResourceCost(Identifier resource, float amount) {
    public static final Codec<ResourceCost> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("resource").forGetter(ResourceCost::resource),
            Codec.floatRange(0, Float.MAX_VALUE).fieldOf("amount").forGetter(ResourceCost::amount)
    ).apply(instance, ResourceCost::new));
}
