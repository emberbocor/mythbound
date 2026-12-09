package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.resources.Identifier;

public final class ResourceTriggers {
    public static final TypeRegistry<ResourceTrigger> REGISTRY = new TypeRegistry<>("resource trigger", "on", ResourceTrigger::codec);

    private ResourceTriggers() {
    }

    public static void register(Identifier id, MapCodec<? extends ResourceTrigger> codec) {
        REGISTRY.register(id, codec);
    }
}
