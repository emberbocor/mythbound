package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.data.IdOrTagList;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * {@code mythbound:food_modifier}: food matching {@code items} (all when omitted) but not {@code exclude} gives
 * {@code nutrition} times the hunger and {@code saturation} times the saturation (below 1 gives less), and the mob
 * effects in {@code block_effects} it would cause do not apply; {@code exhaustion} multiplies how fast hunger drains.
 */
public record FoodModifierAbility(IdOrTagList<Item> items, IdOrTagList<Item> exclude,
                                  float nutrition, float saturation, float exhaustion, IdOrTagList<MobEffect> blockEffects) implements PassiveAbility {
    public static final MapCodec<FoodModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IdOrTagList.codec(Registries.ITEM).optionalFieldOf("items", IdOrTagList.any(Registries.ITEM)).forGetter(FoodModifierAbility::items),
            IdOrTagList.codec(Registries.ITEM).optionalFieldOf("exclude", IdOrTagList.none(Registries.ITEM)).forGetter(FoodModifierAbility::exclude),
            Codec.floatRange(0, 10).optionalFieldOf("nutrition", 1f).forGetter(FoodModifierAbility::nutrition),
            Codec.floatRange(0, 10).optionalFieldOf("saturation", 1f).forGetter(FoodModifierAbility::saturation),
            Codec.floatRange(0, 10).optionalFieldOf("exhaustion", 1f).forGetter(FoodModifierAbility::exhaustion),
            IdOrTagList.codec(Registries.MOB_EFFECT).optionalFieldOf("block_effects", IdOrTagList.none(Registries.MOB_EFFECT)).forGetter(FoodModifierAbility::blockEffects)
    ).apply(instance, FoodModifierAbility::new));

    @Override
    public MapCodec<FoodModifierAbility> codec() {
        return CODEC;
    }

    private boolean matches(ItemStack food) {
        var holder = BuiltInRegistries.ITEM.wrapAsHolder(food.getItem());
        return items.matches(holder) && !exclude.matchesAny(holder);
    }

    @Override
    public double nutritionMultiplier(ItemStack food) {
        return matches(food) ? nutrition : 1.0;
    }

    @Override
    public double saturationMultiplier(ItemStack food) {
        return matches(food) ? saturation : 1.0;
    }

    @Override
    public boolean blocksFoodEffect(ItemStack food, Holder<MobEffect> effect) {
        return matches(food) && blockEffects.matchesAny(effect);
    }

    @Override
    public double exhaustionMultiplier() {
        return exhaustion;
    }
}
