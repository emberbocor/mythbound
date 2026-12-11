package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.ability.runtime.MobRelations;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/**
 * {@code mythbound:mob_neutrality}: mobs of {@code entities} (minus {@code exclude}) do not attack the player first;
 * a mob the player hit fights back for {@link MobRelations#PROVOKE_TICKS} ticks.
 */
public record MobNeutralityAbility(IdOrTagList<EntityType<?>> entities, IdOrTagList<EntityType<?>> exclude) implements PassiveAbility {
    public static final MapCodec<MobNeutralityAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).fieldOf("entities").forGetter(MobNeutralityAbility::entities),
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("exclude", IdOrTagList.none(Registries.ENTITY_TYPE)).forGetter(MobNeutralityAbility::exclude)
    ).apply(instance, MobNeutralityAbility::new));

    @Override
    public MapCodec<MobNeutralityAbility> codec() {
        return CODEC;
    }

    @Override
    public boolean ignoredBy(Mob mob) {
        var type = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(mob.getType());
        return entities.matches(type) && !exclude.matchesAny(type);
    }

    @Override
    public void tick(String key, AbilityContext context) {
        MobRelations.calm(context.player());
    }
}
