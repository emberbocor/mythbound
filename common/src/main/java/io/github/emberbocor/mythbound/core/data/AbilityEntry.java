package io.github.emberbocor.mythbound.core.data;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;

/** A passive ability (or weakness) of an origin or class with the icon, title and text shown on the creation screen. */
public record AbilityEntry(PassiveAbility ability, Optional<Identifier> icon, Optional<Component> name, Optional<Component> description) {
    public static final Codec<AbilityEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AbilityTypes.PASSIVE.mapCodec().forGetter(AbilityEntry::ability),
            Identifier.CODEC.optionalFieldOf("icon").forGetter(AbilityEntry::icon),
            ComponentSerialization.CODEC.optionalFieldOf("name").forGetter(AbilityEntry::name),
            ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(AbilityEntry::description)
    ).apply(instance, AbilityEntry::new));
}
