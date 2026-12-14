package io.github.emberbocor.mythbound.core.network;

import java.util.Optional;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server to client (P6a test): what an entity looks like. Empty origin = no appearance (none, hidden or not created). */
public record AppearancePayload(int entityId, Optional<Identifier> origin, String evolution) implements CustomPacketPayload {
    public static final Type<AppearancePayload> TYPE = new Type<>(Mythbound.id("appearance"));
    public static final StreamCodec<ByteBuf, AppearancePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AppearancePayload::entityId,
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), AppearancePayload::origin,
            ByteBufCodecs.stringUtf8(64), AppearancePayload::evolution,
            AppearancePayload::new);

    @Override
    public Type<AppearancePayload> type() {
        return TYPE;
    }
}
