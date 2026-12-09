package io.github.emberbocor.mythbound.core.data;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Everything loaded from the {@code mythbound/} datapack folders. */
public record DefinitionSet(Map<Identifier, PathDefinition> origins, Map<Identifier, PathDefinition> classes,
                            Map<Identifier, SkillTree> trees, Map<Identifier, ResourceDefinition> resources) {
    public static final DefinitionSet EMPTY = new DefinitionSet(Map.of(), Map.of(), Map.of(), Map.of());
    public static final Codec<DefinitionSet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Identifier.CODEC, PathDefinition.CODEC).fieldOf("origins").forGetter(DefinitionSet::origins),
            Codec.unboundedMap(Identifier.CODEC, PathDefinition.CODEC).fieldOf("classes").forGetter(DefinitionSet::classes),
            Codec.unboundedMap(Identifier.CODEC, SkillTree.CODEC).fieldOf("trees").forGetter(DefinitionSet::trees),
            Codec.unboundedMap(Identifier.CODEC, ResourceDefinition.CODEC).fieldOf("resources").forGetter(DefinitionSet::resources)
    ).apply(instance, DefinitionSet::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, DefinitionSet> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    public Map<Identifier, PathDefinition> paths(PathType type) {
        return type == PathType.ORIGIN ? origins : classes;
    }

    @Nullable
    public PathDefinition path(PathType type, Optional<Identifier> id) {
        return id.map(paths(type)::get).orElse(null);
    }

    @Nullable
    public SkillTree tree(@Nullable PathDefinition definition) {
        return definition == null ? null : trees.get(definition.tree());
    }

    /** Ids sorted by {@code order}, then id. */
    public List<Identifier> sorted(PathType type) {
        Map<Identifier, PathDefinition> map = paths(type);
        return map.keySet().stream()
                .sorted(Comparator.comparingInt((Identifier id) -> map.get(id).order()).thenComparing(Identifier::toString))
                .toList();
    }
}
