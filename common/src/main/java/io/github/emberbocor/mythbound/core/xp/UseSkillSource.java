package io.github.emberbocor.mythbound.core.xp;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.api.XpSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;

/** {@code mythbound:use_skill}: XP each time an active skill of this origin or class is used. */
public record UseSkillSource(int xp) implements XpSource {
    public static final MapCodec<UseSkillSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("xp").forGetter(UseSkillSource::xp)
    ).apply(instance, UseSkillSource::new));

    @Override
    public MapCodec<UseSkillSource> codec() {
        return CODEC;
    }

    @Override
    public int onSkillUsed(ServerPlayer player, PathType path) {
        return xp;
    }
}
