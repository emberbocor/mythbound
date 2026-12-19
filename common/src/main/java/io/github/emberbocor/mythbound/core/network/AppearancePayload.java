package io.github.emberbocor.mythbound.core.network;

import java.util.Optional;
import java.util.UUID;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** An empty form clears the previous selection. The preference is independent of having a character. */
public record AppearancePayload(Identifier dimension, int entityId, UUID player, boolean enabled,
                                Optional<Form> form) implements CustomPacketPayload {
    public record Form(Identifier origin, Optional<String> evolution) {
        private static final StreamCodec<ByteBuf, Form> CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Form::origin,
                ByteBufCodecs.optional(ByteBufCodecs.STRING_UTF8), Form::evolution,
                Form::new);
    }

    public static final Type<AppearancePayload> TYPE = new Type<>(Mythbound.id("appearance"));
    public static final StreamCodec<ByteBuf, AppearancePayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, AppearancePayload::dimension,
            ByteBufCodecs.VAR_INT, AppearancePayload::entityId,
            UUIDUtil.STREAM_CODEC, AppearancePayload::player,
            ByteBufCodecs.BOOL, AppearancePayload::enabled,
            ByteBufCodecs.optional(Form.CODEC), AppearancePayload::form,
            AppearancePayload::new);

    @Override
    public Type<AppearancePayload> type() {
        return TYPE;
    }
}
