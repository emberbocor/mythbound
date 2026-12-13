package io.github.emberbocor.mythbound.core.data;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ResourceCondition;
import io.github.emberbocor.mythbound.core.api.ResourceConditions;
import io.github.emberbocor.mythbound.core.api.ResourceTrigger;
import io.github.emberbocor.mythbound.core.api.ResourceTriggers;
import io.github.emberbocor.mythbound.core.resource.AlwaysCondition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.ExtraCodecs;

/**
 * A resource bar. {@code description} says how it fills and drains (shown on the character screen). {@code gain} triggers react to events; {@code regen} rules add {@code amount} (negative drains)
 * every {@code interval} ticks while their condition holds. The player counts as in combat for
 * {@code combat_timeout} ticks after dealing or taking damage.
 */
public record ResourceDefinition(Component name, Component description, int color, float max, float start, int combatTimeout,
                                 List<ResourceTrigger> gain, List<Regen> regen) {
    public static final Codec<ResourceDefinition> CODEC = RecordCodecBuilder.<ResourceDefinition>create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(ResourceDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(ResourceDefinition::description),
            MythCodecs.HEX_COLOR.optionalFieldOf("color", 0xFF3F76E4).forGetter(ResourceDefinition::color),
            Codec.floatRange(1, 100000).fieldOf("max").forGetter(ResourceDefinition::max),
            Codec.floatRange(0, 100000).optionalFieldOf("start", 0f).forGetter(ResourceDefinition::start),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("combat_timeout", 100).forGetter(ResourceDefinition::combatTimeout),
            ResourceTriggers.REGISTRY.codec().listOf().optionalFieldOf("gain", List.of()).forGetter(ResourceDefinition::gain),
            Regen.CODEC.listOf().optionalFieldOf("regen", List.of()).forGetter(ResourceDefinition::regen)
    ).apply(instance, ResourceDefinition::new)).validate(def -> def.start() <= def.max()
            ? DataResult.success(def) : DataResult.error(() -> "start must not be above max"));

    public record Regen(float amount, int interval, ResourceCondition when) {
        public static final Codec<Regen> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.FLOAT.fieldOf("amount").forGetter(Regen::amount),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("interval", 20).forGetter(Regen::interval),
                ResourceConditions.REGISTRY.codecWithShorthand().optionalFieldOf("when", AlwaysCondition.INSTANCE).forGetter(Regen::when)
        ).apply(instance, Regen::new));
    }
}
