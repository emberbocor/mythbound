package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** No client item data or slot assignments are accepted. */
public record RecoveryReply(long token, Status status) implements CustomPacketPayload {
    public enum Status { READY, BUSY, ACK }

    public static final Type<RecoveryReply> TYPE = new Type<>(Mythbound.id("recovery_reply"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RecoveryReply> STREAM_CODEC = StreamCodec.of(
            (buf, reply) -> {
                buf.writeLong(reply.token);
                buf.writeEnum(reply.status);
            }, buf -> new RecoveryReply(buf.readLong(), buf.readEnum(Status.class)));

    @Override
    public Type<RecoveryReply> type() {
        return TYPE;
    }
}
