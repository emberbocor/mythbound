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

/**
 * {@code mythbound:mob_fear}: mobs of {@code entities} within {@code radius} keep away from the player, as creepers and
 * phantoms do from cats: they lose the player as target, creepers stop swelling and walk away.
 */
public record MobFearAbility(IdOrTagList<EntityType<?>> entities, double radius) implements PassiveAbility {
    public static final MapCodec<MobFearAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).fieldOf("entities").forGetter(MobFearAbility::entities),
            Codec.doubleRange(1, 32).optionalFieldOf("radius", 6.0).forGetter(MobFearAbility::radius)
    ).apply(instance, MobFearAbility::new));

    @Override
    public MapCodec<MobFearAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (context.player().tickCount % 5 == 0) {
            MobRelations.scare(context.player(), entities, radius);
        }
    }
}
