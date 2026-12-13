package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the player just evolved or specialized through this node; plays the evolution animation. */
public record EvolutionPayload(PathType path, String node) implements CustomPacketPayload {
    public static final Type<EvolutionPayload> TYPE = new Type<>(Mythbound.id("evolution"));
    public static final StreamCodec<ByteBuf, EvolutionPayload> STREAM_CODEC = StreamCodec.composite(
            PathType.STREAM_CODEC, EvolutionPayload::path,
            ByteBufCodecs.stringUtf8(64), EvolutionPayload::node,
            EvolutionPayload::new);

    @Override
    public Type<EvolutionPayload> type() {
        return TYPE;
    }
}
