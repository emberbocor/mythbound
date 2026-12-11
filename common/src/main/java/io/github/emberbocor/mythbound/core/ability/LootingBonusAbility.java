package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import net.minecraft.util.ExtraCodecs;

/** {@code mythbound:looting_bonus}: {@code levels} more Looting on top of the enchantment (Looting III + 1 = Looting IV). */
public record LootingBonusAbility(int levels) implements PassiveAbility {
    public static final MapCodec<LootingBonusAbility> CODEC = ExtraCodecs.intRange(0, 10).fieldOf("levels")
            .xmap(LootingBonusAbility::new, LootingBonusAbility::levels);

    @Override
    public MapCodec<LootingBonusAbility> codec() {
        return CODEC;
    }

    @Override
    public int lootingBonus() {
        return levels;
    }
}
