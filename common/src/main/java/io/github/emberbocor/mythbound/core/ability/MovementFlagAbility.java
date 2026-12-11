package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.MapCodec;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;

/** {@code mythbound:silent_steps} (footsteps trigger no vibrations) and {@code mythbound:no_trample} (farmland is never trampled). */
public record MovementFlagAbility(Kind kind) implements PassiveAbility {
    public static final MapCodec<MovementFlagAbility> SILENT_STEPS = MapCodec.unit(new MovementFlagAbility(Kind.SILENT_STEPS));
    public static final MapCodec<MovementFlagAbility> NO_TRAMPLE = MapCodec.unit(new MovementFlagAbility(Kind.NO_TRAMPLE));

    public enum Kind {
        SILENT_STEPS, NO_TRAMPLE
    }

    @Override
    public MapCodec<MovementFlagAbility> codec() {
        return kind == Kind.SILENT_STEPS ? SILENT_STEPS : NO_TRAMPLE;
    }

    @Override
    public boolean silentSteps() {
        return kind == Kind.SILENT_STEPS;
    }

    @Override
    public boolean noTrample() {
        return kind == Kind.NO_TRAMPLE;
    }
}
