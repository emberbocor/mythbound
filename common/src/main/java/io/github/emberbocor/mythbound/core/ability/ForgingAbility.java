package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/**
 * {@code mythbound:forging}: armor the player crafts or upgrades gets {@code armor_toughness} per piece, weapons and
 * tools get {@code attack_damage}. The bonus is stored on the item (marked "Dwarf-forged"), works for whoever uses it,
 * adds to the item's own attributes and never stacks on a second upgrade; several forging abilities add up.
 */
public record ForgingAbility(float armorToughness, float attackDamage) implements PassiveAbility {
    public static final MapCodec<ForgingAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 100).optionalFieldOf("armor_toughness", 0f).forGetter(ForgingAbility::armorToughness),
            Codec.floatRange(0, 100).optionalFieldOf("attack_damage", 0f).forGetter(ForgingAbility::attackDamage)
    ).apply(instance, ForgingAbility::new));

    @Override
    public MapCodec<ForgingAbility> codec() {
        return CODEC;
    }

    @Override
    public float forgedArmorToughness() {
        return armorToughness;
    }

    @Override
    public float forgedAttackDamage() {
        return attackDamage;
    }
}
