package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

/**
 * A passive ability, active while its origin, class or skill tree node is active. Register new types with
 * {@link AbilityTypes#register}.
 */
public interface PassiveAbility {
    MapCodec<? extends PassiveAbility> codec();

    /** Called whenever the passives of a player are rebuilt. */
    default void collect(PassiveContext context) {
    }

    /** Multiplier for XP gained on {@code path}. */
    default double xpMultiplier(PathType path) {
        return 1.0;
    }

    /** Extra skill points on {@code path} at {@code level}. */
    default int bonusSkillPoints(PathType path, int level) {
        return 0;
    }
}
