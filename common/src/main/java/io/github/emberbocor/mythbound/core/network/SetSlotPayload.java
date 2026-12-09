package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: put an active skill into a slot (empty node clears it). */

public record SetSlotPayload(PathType path, int slot, String node) implements CustomPacketPayload {
    public static final Type<SetSlotPayload> TYPE = new Type<>(Mythbound.id("set_slot"));
    public static final StreamCodec<ByteBuf, SetSlotPayload> STREAM_CODEC = StreamCodec.composite(
            PathType.STREAM_CODEC, SetSlotPayload::path,
            ByteBufCodecs.VAR_INT, SetSlotPayload::slot,
            ByteBufCodecs.stringUtf8(64), SetSlotPayload::node,
            SetSlotPayload::new);

    @Override
    public Type<SetSlotPayload> type() {
        return TYPE;
    }
}
