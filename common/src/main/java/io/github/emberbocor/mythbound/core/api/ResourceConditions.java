package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.resources.Identifier;

public final class ResourceConditions {
    public static final TypeRegistry<ResourceCondition> REGISTRY = new TypeRegistry<>("resource condition", "type", ResourceCondition::codec);

    private ResourceConditions() {
    }

    public static void register(Identifier id, MapCodec<? extends ResourceCondition> codec) {
        REGISTRY.register(id, codec);
    }
}
