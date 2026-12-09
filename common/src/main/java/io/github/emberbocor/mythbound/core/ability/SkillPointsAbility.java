package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.util.ExtraCodecs;

/**
 * {@code mythbound:skill_points}: {@code amount} extra skill points on the given path, plus {@code amount} more every
 * {@code every_levels} levels when set.
 */
public record SkillPointsAbility(PathScope path, int amount, int everyLevels) implements PassiveAbility {
    public static final MapCodec<SkillPointsAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PathScope.CODEC.optionalFieldOf("path", PathScope.BOTH).forGetter(SkillPointsAbility::path),
            Codec.intRange(-1000, 1000).fieldOf("amount").forGetter(SkillPointsAbility::amount),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("every_levels", 0).forGetter(SkillPointsAbility::everyLevels)
    ).apply(instance, SkillPointsAbility::new));

    @Override
    public MapCodec<SkillPointsAbility> codec() {
        return CODEC;
    }

    @Override
    public int bonusSkillPoints(PathType type, int level) {
        if (!path.includes(type)) {
            return 0;
        }
        return everyLevels > 0 ? amount * (1 + level / everyLevels) : amount;
    }
}
