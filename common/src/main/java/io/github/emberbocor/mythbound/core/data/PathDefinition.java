package io.github.emberbocor.mythbound.core.data;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.XpSource;
import io.github.emberbocor.mythbound.core.api.XpSources;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;

/** An origin or a class (same format). */
public record PathDefinition(Component name, Component subtitle, Component description, Identifier icon, int order, Optional<Identifier> resource,
                             Identifier tree, List<AbilityEntry> abilities, List<AbilityEntry> weaknesses,
                             List<ItemStackTemplate> starterKit, List<XpSource> xpSources) {
    public static final Codec<PathDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(PathDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("subtitle", Component.empty()).forGetter(PathDefinition::subtitle),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(PathDefinition::description),
            Identifier.CODEC.optionalFieldOf("icon", Identifier.withDefaultNamespace("book")).forGetter(PathDefinition::icon),
            Codec.INT.optionalFieldOf("order", 0).forGetter(PathDefinition::order),
            Identifier.CODEC.optionalFieldOf("resource").forGetter(PathDefinition::resource),
            Identifier.CODEC.fieldOf("tree").forGetter(PathDefinition::tree),
            AbilityEntry.CODEC.listOf().optionalFieldOf("abilities", List.of()).forGetter(PathDefinition::abilities),
            AbilityEntry.CODEC.listOf().optionalFieldOf("weaknesses", List.of()).forGetter(PathDefinition::weaknesses),
            ItemStackTemplate.CODEC.listOf().optionalFieldOf("starter_kit", List.of()).forGetter(PathDefinition::starterKit),
            XpSources.REGISTRY.codec().listOf().optionalFieldOf("xp_sources", List.of()).forGetter(PathDefinition::xpSources)
    ).apply(instance, PathDefinition::new));
}
