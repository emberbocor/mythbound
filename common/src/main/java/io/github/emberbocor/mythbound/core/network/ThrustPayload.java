package io.github.emberbocor.mythbound.core.network;

import java.util.UUID;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Optional visual signal for observers only. No input or resource values. */
public record ThrustPayload(Identifier dimension, int entityId, UUID player, boolean active) implements CustomPacketPayload {
    public static final Type<ThrustPayload> TYPE = new Type<>(Mythbound.id("dragon_thrust"));
    public static final StreamCodec<ByteBuf, ThrustPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, ThrustPayload::dimension,
            ByteBufCodecs.VAR_INT, ThrustPayload::entityId,
            UUIDUtil.STREAM_CODEC, ThrustPayload::player,
            ByteBufCodecs.BOOL, ThrustPayload::active,
            ThrustPayload::new);

    @Override
    public Type<ThrustPayload> type() {
        return TYPE;
    }
}
