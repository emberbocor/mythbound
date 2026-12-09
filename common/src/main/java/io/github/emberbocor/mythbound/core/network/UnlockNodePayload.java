package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: unlock a skill tree node. */

public record UnlockNodePayload(PathType path, String node) implements CustomPacketPayload {
    public static final Type<UnlockNodePayload> TYPE = new Type<>(Mythbound.id("unlock_node"));
    public static final StreamCodec<ByteBuf, UnlockNodePayload> STREAM_CODEC = StreamCodec.composite(
            PathType.STREAM_CODEC, UnlockNodePayload::path,
            ByteBufCodecs.stringUtf8(64), UnlockNodePayload::node,
            UnlockNodePayload::new);

    @Override
    public Type<UnlockNodePayload> type() {
        return TYPE;
    }
}
