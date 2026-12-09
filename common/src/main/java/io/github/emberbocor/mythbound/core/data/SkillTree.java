package io.github.emberbocor.mythbound.core.data;

import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record SkillTree(Map<String, SkillNode> nodes) {
    public static final Codec<SkillTree> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(MythCodecs.KEY, SkillNode.CODEC).fieldOf("nodes").forGetter(SkillTree::nodes)
    ).apply(instance, SkillTree::new));

    @Nullable
    public SkillNode node(String key) {
        return nodes.get(key);
    }
}
