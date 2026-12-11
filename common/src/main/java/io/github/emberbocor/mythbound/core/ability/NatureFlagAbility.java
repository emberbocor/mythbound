package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/**
 * {@code mythbound:inverted_healing} (Instant Health hurts and Instant Damage heals, as for undead mobs),
 * {@code mythbound:piglin_neutral} (piglins act as if the player wore gold armor) and {@code mythbound:stare_immunity}
 * (endermen do not get angry when looked at).
 */
public record NatureFlagAbility(Kind kind) implements PassiveAbility {
    public static final MapCodec<NatureFlagAbility> INVERTED_HEALING = MapCodec.unit(new NatureFlagAbility(Kind.INVERTED_HEALING));
    public static final MapCodec<NatureFlagAbility> PIGLIN_NEUTRAL = MapCodec.unit(new NatureFlagAbility(Kind.PIGLIN_NEUTRAL));
    public static final MapCodec<NatureFlagAbility> STARE_IMMUNITY = MapCodec.unit(new NatureFlagAbility(Kind.STARE_IMMUNITY));

    public enum Kind {
        INVERTED_HEALING, PIGLIN_NEUTRAL, STARE_IMMUNITY
    }

    @Override
    public MapCodec<NatureFlagAbility> codec() {
        return switch (kind) {
            case INVERTED_HEALING -> INVERTED_HEALING;
            case PIGLIN_NEUTRAL -> PIGLIN_NEUTRAL;
            case STARE_IMMUNITY -> STARE_IMMUNITY;
        };
    }

    @Override
    public boolean invertedHealing() {
        return kind == Kind.INVERTED_HEALING;
    }

    @Override
    public boolean piglinNeutral() {
        return kind == Kind.PIGLIN_NEUTRAL;
    }

    @Override
    public boolean stareImmune() {
        return kind == Kind.STARE_IMMUNITY;
    }
}
