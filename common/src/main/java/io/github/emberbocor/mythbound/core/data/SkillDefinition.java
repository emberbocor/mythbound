package io.github.emberbocor.mythbound.core.data;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.ActiveSkill;
import io.github.emberbocor.mythbound.core.api.AbilityTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

/** An active skill: its effect type plus cooldown (ticks), cost, particles and sound, all in one JSON object. */
public record SkillDefinition(ActiveSkill effect, int cooldown, Optional<ResourceCost> cost, List<ParticleSpec> particles,
                              Optional<Identifier> sound) {
    public static final MapCodec<SkillDefinition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            AbilityTypes.ACTIVE.mapCodec().forGetter(SkillDefinition::effect),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("cooldown", 0).forGetter(SkillDefinition::cooldown),
            ResourceCost.CODEC.optionalFieldOf("cost").forGetter(SkillDefinition::cost),
            ParticleSpec.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(SkillDefinition::particles),
            Identifier.CODEC.optionalFieldOf("sound").forGetter(SkillDefinition::sound)
    ).apply(instance, SkillDefinition::new));
    public static final Codec<SkillDefinition> CODEC = MAP_CODEC.codec();
}
