package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.resources.Identifier;

/** XP source types, chosen by {@code type} in the {@code xp_sources} list of an origin or class. */
public final class XpSources {
    public static final TypeRegistry<XpSource> REGISTRY = new TypeRegistry<>("XP source", "type", XpSource::codec);

    private XpSources() {
    }

    public static void register(Identifier id, MapCodec<? extends XpSource> codec) {
        REGISTRY.register(id, codec);
    }
}
