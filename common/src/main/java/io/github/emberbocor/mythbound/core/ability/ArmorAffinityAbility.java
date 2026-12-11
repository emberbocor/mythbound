package io.github.emberbocor.mythbound.core.ability;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * {@code mythbound:armor_affinity}: worn armor pieces of {@code items} lose no durability on a hit with
 * {@code durability_chance}, and each worn piece adds the {@code modifiers} once.
 */
public record ArmorAffinityAbility(IdOrTagList<Item> items, float durabilityChance, List<Modifier> modifiers) implements PassiveAbility {
    private static final int REFRESH = 20;
    public static final MapCodec<ArmorAffinityAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ITEM).fieldOf("items").forGetter(ArmorAffinityAbility::items),
            Codec.floatRange(0, 1).optionalFieldOf("durability_chance", 0f).forGetter(ArmorAffinityAbility::durabilityChance),
            Modifier.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(ArmorAffinityAbility::modifiers)
    ).apply(instance, ArmorAffinityAbility::new));

    @Override
    public MapCodec<ArmorAffinityAbility> codec() {
        return CODEC;
    }

    @Override
    public float armorSaveChance(ItemStack armor) {
        return matches(armor) ? durabilityChance : 0;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        ServerPlayer player = context.player();
        if (modifiers.isEmpty() || player.tickCount % REFRESH != 0) {
            return;
        }
        int pieces = 0;
        for (EquipmentSlot slot : EquipmentSlotGroup.ARMOR) {
            if (matches(player.getItemBySlot(slot))) {
                pieces++;
            }
        }
        for (int i = 0; i < modifiers.size(); i++) {
            Modifier modifier = modifiers.get(i);
            if (pieces > 0) {
                AbilityRuntime.addTimedAttribute(player, modifier.attribute(), new AttributeModifier(
                        Mythbound.id("armor_affinity/" + context.path().getSerializedName() + "/" + key + "/" + i), modifier.amount() * pieces, modifier.operation()), REFRESH * 2);
            }
        }
    }

    private boolean matches(ItemStack stack) {
        return !stack.isEmpty() && items.matchesAny(BuiltInRegistries.ITEM.wrapAsHolder(stack.getItem()));
    }

    public record Modifier(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        public static final Codec<Modifier> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(Modifier::attribute),
                Codec.DOUBLE.fieldOf("amount").forGetter(Modifier::amount),
                AttributeModifier.Operation.CODEC.optionalFieldOf("operation", AttributeModifier.Operation.ADD_VALUE).forGetter(Modifier::operation)
        ).apply(instance, Modifier::new));
    }
}
