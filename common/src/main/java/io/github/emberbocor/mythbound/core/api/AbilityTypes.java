package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.resources.Identifier;

public final class AbilityTypes {
    public static final TypeRegistry<PassiveAbility> REGISTRY = new TypeRegistry<>("passive ability", "type", PassiveAbility::codec);

    private AbilityTypes() {
    }

    public static void register(Identifier id, MapCodec<? extends PassiveAbility> codec) {
        REGISTRY.register(id, codec);
    }
}
