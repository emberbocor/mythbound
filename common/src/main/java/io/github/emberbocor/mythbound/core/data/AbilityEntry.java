package io.github.emberbocor.mythbound.core.data;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;

/** A passive ability of an origin or class with the text shown on the creation screen. */
public record AbilityEntry(PassiveAbility ability, Optional<Component> description) {
    public static final Codec<AbilityEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AbilityTypes.REGISTRY.mapCodec().forGetter(AbilityEntry::ability),
            ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(AbilityEntry::description)
    ).apply(instance, AbilityEntry::new));
}
