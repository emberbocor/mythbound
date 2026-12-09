package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client to server: the choices of the creation wizard. */

public record CreateCharacterPayload(Identifier origin, Identifier clazz) implements CustomPacketPayload {
    public static final Type<CreateCharacterPayload> TYPE = new Type<>(Mythbound.id("create_character"));
    public static final StreamCodec<ByteBuf, CreateCharacterPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, CreateCharacterPayload::origin,
            Identifier.STREAM_CODEC, CreateCharacterPayload::clazz,
            CreateCharacterPayload::new);

    @Override
    public Type<CreateCharacterPayload> type() {
        return TYPE;
    }
}
