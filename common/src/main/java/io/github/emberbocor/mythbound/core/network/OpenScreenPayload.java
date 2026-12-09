package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: open the creation wizard or a change / respec screen. */

public record OpenScreenPayload(ScreenKind kind) implements CustomPacketPayload {
    public static final Type<OpenScreenPayload> TYPE = new Type<>(Mythbound.id("open_screen"));
    public static final StreamCodec<ByteBuf, OpenScreenPayload> STREAM_CODEC = ScreenKind.STREAM_CODEC.map(OpenScreenPayload::new, OpenScreenPayload::kind);

    @Override
    public Type<OpenScreenPayload> type() {
        return TYPE;
    }
}
