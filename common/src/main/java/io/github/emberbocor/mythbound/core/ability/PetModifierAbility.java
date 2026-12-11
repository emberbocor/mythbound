package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.runtime.Pets;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.phys.AABB;

/**
 * {@code mythbound:pet_modifier}: tamed pets of the player matching {@code entities} within {@code radius} get
 * {@code modifiers}. They are refreshed every 40 ticks and removed soon after the pet is no longer covered.
 */
public record PetModifierAbility(IdOrTagList<EntityType<?>> entities, double radius, List<Modifier> modifiers) implements PassiveAbility {
    private static final int INTERVAL = 40;
    public static final MapCodec<PetModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ENTITY_TYPE).optionalFieldOf("entities", IdOrTagList.any(Registries.ENTITY_TYPE)).forGetter(PetModifierAbility::entities),
            Codec.doubleRange(1, 64).optionalFieldOf("radius", 32.0).forGetter(PetModifierAbility::radius),
            Modifier.CODEC.listOf().fieldOf("modifiers").forGetter(PetModifierAbility::modifiers)
    ).apply(instance, PetModifierAbility::new));

    @Override
    public MapCodec<PetModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        ServerPlayer player = context.player();
        if (player.tickCount % INTERVAL != 0) {
            return;
        }
        for (LivingEntity pet : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(player.position(), player.position()).inflate(radius),
                entity -> entity.isAlive() && Allies.isPet(player, entity) && entities.matches(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(entity.getType())))) {
            for (int i = 0; i < modifiers.size(); i++) {
                Modifier modifier = modifiers.get(i);
                Pets.keep(pet, modifier.attribute(), new AttributeModifier(Mythbound.id("pet/" + key + "/" + i), modifier.amount(), modifier.operation()));
            }
        }
    }

    public record Modifier(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        public static final Codec<Modifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(Modifier::attribute),
                Codec.DOUBLE.fieldOf("amount").forGetter(Modifier::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE).forGetter(Modifier::operation)
        ).apply(instance, Modifier::new));
    }
}
