package io.github.emberbocor.mythbound.core.data;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/**
 * One node of a skill tree. {@code auto} nodes unlock by themselves when their requirements are met; nodes sharing
 * an {@code exclusive_group} exclude each other (a permanent choice); {@code revokes} switches off older nodes.
 */
public record SkillNode(Component name, Component description, Identifier icon, List<Integer> position, int level, int cost,
                        List<String> requires, boolean auto, Optional<String> exclusiveGroup, List<PassiveAbility> abilities,
                        Optional<SkillDefinition> skill, Optional<Evolution> evolution, List<String> revokes) {
    private static final Codec<List<Integer>> POSITION = Codec.INT.listOf().validate(list -> list.size() == 2
            ? DataResult.success(list) : DataResult.error(() -> "position must be [column, row]"));
    public static final Codec<SkillNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(SkillNode::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(SkillNode::description),
            Identifier.CODEC.optionalFieldOf("icon", Identifier.withDefaultNamespace("book")).forGetter(SkillNode::icon),
            POSITION.optionalFieldOf("position", List.of(0, 0)).forGetter(SkillNode::position),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("level", 1).forGetter(SkillNode::level),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cost", 1).forGetter(SkillNode::cost),
            MythCodecs.KEY.listOf().optionalFieldOf("requires", List.of()).forGetter(SkillNode::requires),
            Codec.BOOL.optionalFieldOf("auto", false).forGetter(SkillNode::auto),
            MythCodecs.KEY.optionalFieldOf("exclusive_group").forGetter(SkillNode::exclusiveGroup),
            AbilityTypes.REGISTRY.codec().listOf().optionalFieldOf("abilities", List.of()).forGetter(SkillNode::abilities),
            SkillDefinition.CODEC.optionalFieldOf("skill").forGetter(SkillNode::skill),
            Evolution.CODEC.optionalFieldOf("evolution").forGetter(SkillNode::evolution),
            MythCodecs.KEY.listOf().optionalFieldOf("revokes", List.of()).forGetter(SkillNode::revokes)
    ).apply(instance, SkillNode::new));

    public int column() {
        return position.get(0);
    }

    public int row() {
        return position.get(1);
    }
}
