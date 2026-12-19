package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SetAppearancePayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<SetAppearancePayload> TYPE = new Type<>(Mythbound.id("set_appearance"));
    public static final StreamCodec<ByteBuf, SetAppearancePayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(SetAppearancePayload::new, SetAppearancePayload::enabled);

    @Override
    public Type<SetAppearancePayload> type() {
        return TYPE;
    }
}
