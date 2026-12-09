package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * {@code mythbound:food_modifier}: food matching {@code items} (all when omitted) gives {@code nutrition} times the
 * hunger and {@code saturation} times the saturation; {@code exhaustion} multiplies how fast hunger drains.
 */
public record FoodModifierAbility(IdOrTagList<Item> items, float nutrition, float saturation, float exhaustion) implements PassiveAbility {
    public static final MapCodec<FoodModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ITEM).optionalFieldOf("items", IdOrTagList.any(Registries.ITEM)).forGetter(FoodModifierAbility::items),
            Codec.floatRange(0, 10).optionalFieldOf("nutrition", 1f).forGetter(FoodModifierAbility::nutrition),
            Codec.floatRange(0, 10).optionalFieldOf("saturation", 1f).forGetter(FoodModifierAbility::saturation),
            Codec.floatRange(0, 10).optionalFieldOf("exhaustion", 1f).forGetter(FoodModifierAbility::exhaustion)
    ).apply(instance, FoodModifierAbility::new));

    @Override
    public MapCodec<FoodModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public double nutritionMultiplier(ItemStack food) {
        return items.matches(BuiltInRegistries.ITEM.wrapAsHolder(food.getItem())) ? nutrition : 1.0;
    }

    @Override
    public double saturationMultiplier(ItemStack food) {
        return items.matches(BuiltInRegistries.ITEM.wrapAsHolder(food.getItem())) ? saturation : 1.0;
    }

    @Override
    public double exhaustionMultiplier() {
        return exhaustion;
    }
}
