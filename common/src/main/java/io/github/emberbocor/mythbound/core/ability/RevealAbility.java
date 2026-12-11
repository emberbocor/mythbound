package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.Reveals;
import io.github.emberbocor.mythbound.core.api.AbilityCondition;
import io.github.emberbocor.mythbound.core.api.AbilityConditions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:reveal} (passive): while {@code condition} holds, living entities within {@code radius} matching
 * {@code entities} (all but players when omitted) glow through walls, seen only by the player. Checked every
 * {@code interval} ticks.
 */
public record RevealAbility(AbilityCondition condition, double radius, Optional<IdOrTagList<EntityType<?>>> entities, int interval) implements PassiveAbility {
    public static final MapCodec<RevealAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            AbilityConditions.CODEC.fieldOf("condition").forGetter(RevealAbility::condition),
            Codec.doubleRange(1, 64).optionalFieldOf("radius", 12.0).forGetter(RevealAbility::radius),
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities").forGetter(RevealAbility::entities),
            ExtraCodecs.intRange(5, 200).optionalFieldOf("interval", 20).forGetter(RevealAbility::interval)
    ).apply(instance, RevealAbility::new));

    @Override
    public MapCodec<RevealAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (context.player().tickCount % interval == 0 && condition.test(context)) {
            Reveals.start(context.player(), new RevealSkill(radius, interval + 5, entities, Optional.empty(), 1, 1));
        }
    }
}
