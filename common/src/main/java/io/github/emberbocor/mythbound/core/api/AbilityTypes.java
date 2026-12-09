package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

/** Passive abilities (origin, class and node {@code abilities}) and active skills (node {@code skill}). */
public final class AbilityTypes {
    public static final TypeRegistry<PassiveAbility> PASSIVE = new TypeRegistry<>("passive ability", "type", PassiveAbility::codec);
    public static final TypeRegistry<ActiveSkill> ACTIVE = new TypeRegistry<>("active skill", "type", ActiveSkill::codec);

    private AbilityTypes() {
    }

    public static void registerPassive(Identifier id, MapCodec<? extends PassiveAbility> codec) {
        PASSIVE.register(id, codec);
    }

    public static void registerActive(Identifier id, MapCodec<? extends ActiveSkill> codec) {
        ACTIVE.register(id, codec);
    }
}
