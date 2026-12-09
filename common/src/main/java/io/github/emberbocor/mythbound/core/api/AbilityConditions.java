package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

public final class AbilityConditions {
    public static final TypeRegistry<AbilityCondition> REGISTRY = new TypeRegistry<>("ability condition", "type", AbilityCondition::codec);
    /** A condition object, or the id of a condition without fields. */
    public static final Codec<AbilityCondition> CODEC = Codec.lazyInitialized(REGISTRY::codecWithShorthand);

    private AbilityConditions() {
    }

    public static void register(Identifier id, MapCodec<? extends AbilityCondition> codec) {
        REGISTRY.register(id, codec);
    }
}
