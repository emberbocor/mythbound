package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: confirm a change screen. {@code value} is the new origin or class id, or {@code origin} /
 * {@code class} for a respec.
 */

public record ChangeChoicePayload(ScreenKind kind, String value) implements CustomPacketPayload {
    public static final Type<ChangeChoicePayload> TYPE = new Type<>(Mythbound.id("change_choice"));
    public static final StreamCodec<ByteBuf, ChangeChoicePayload> STREAM_CODEC = StreamCodec.composite(
            ScreenKind.STREAM_CODEC, ChangeChoicePayload::kind,
            ByteBufCodecs.stringUtf8(256), ChangeChoicePayload::value,
            ChangeChoicePayload::new);

    @Override
    public Type<ChangeChoicePayload> type() {
        return TYPE;
    }
}
