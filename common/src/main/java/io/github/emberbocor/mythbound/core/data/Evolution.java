package io.github.emberbocor.mythbound.core.data;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;

/** Marks a skill tree node as an evolution: a new display name and optionally another resource bar. */
public record Evolution(Component name, Optional<Identifier> resource) {
    public static final Codec<Evolution> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(Evolution::name),
            Identifier.CODEC.optionalFieldOf("resource").forGetter(Evolution::resource)
    ).apply(instance, Evolution::new));
}
