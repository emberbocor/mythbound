package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:anvil_modifier}: anvil level costs times {@code cost}; repairs restore {@code repair_bonus} more durability. */
public record AnvilModifierAbility(double cost, double repairBonus) implements PassiveAbility {
    public static final MapCodec<AnvilModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0, 10).optionalFieldOf("cost", 1.0).forGetter(AnvilModifierAbility::cost),
            Codec.doubleRange(0, 10).optionalFieldOf("repair_bonus", 0.0).forGetter(AnvilModifierAbility::repairBonus)
    ).apply(instance, AnvilModifierAbility::new));

    @Override
    public MapCodec<AnvilModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public double anvilCostMultiplier() {
        return cost;
    }

    @Override
    public double anvilRepairBonus() {
        return repairBonus;
    }
}
