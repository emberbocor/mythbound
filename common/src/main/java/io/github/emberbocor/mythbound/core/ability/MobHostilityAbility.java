package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.MobRelations;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;

/** {@code mythbound:mob_hostility}: mobs of {@code entities} within {@code radius} that see the player attack them (once a second). */
public record MobHostilityAbility(IdOrTagList<EntityType<?>> entities, double radius) implements PassiveAbility {
    public static final MapCodec<MobHostilityAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).fieldOf("entities").forGetter(MobHostilityAbility::entities),
            Codec.doubleRange(1, 64).optionalFieldOf("radius", 16.0).forGetter(MobHostilityAbility::radius)
    ).apply(instance, MobHostilityAbility::new));

    @Override
    public MapCodec<MobHostilityAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (context.player().tickCount % 20 == 0) {
            MobRelations.provoke(context.player(), entities, radius);
        }
    }
}
