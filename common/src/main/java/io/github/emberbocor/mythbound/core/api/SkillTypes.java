package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.MapCodec;

import net.minecraft.resources.Identifier;

public final class SkillTypes {
    public static final TypeRegistry<ActiveSkill> REGISTRY = new TypeRegistry<>("active skill", "type", ActiveSkill::codec);

    private SkillTypes() {
    }

    public static void register(Identifier id, MapCodec<? extends ActiveSkill> codec) {
        REGISTRY.register(id, codec);
    }
}
