package io.github.emberbocor.mythbound.core.api;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** The two progression paths of a character. */
public enum PathType implements StringRepresentable {
    ORIGIN("origin"),
    CLASS("class");

    public static final Codec<PathType> CODEC = StringRepresentable.fromEnum(PathType::values);
    public static final StreamCodec<ByteBuf, PathType> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);

    private final String name;

    PathType(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
