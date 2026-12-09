package io.github.emberbocor.mythbound.core.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public enum ScreenKind {
    CREATE, CHANGE_ORIGIN, CHANGE_CLASS, RESPEC;

    public static final StreamCodec<ByteBuf, ScreenKind> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Enum::ordinal);
}
