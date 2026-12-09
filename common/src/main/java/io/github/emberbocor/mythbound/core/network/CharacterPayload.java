package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client, only to the owner: the full character plus values computed from the server config. */

public record CharacterPayload(CharacterData data, PathStatus origin, PathStatus clazz) implements CustomPacketPayload {
    public static final Type<CharacterPayload> TYPE = new Type<>(Mythbound.id("character"));
    public static final StreamCodec<ByteBuf, CharacterPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.fromCodec(CharacterData.CODEC), CharacterPayload::data,
            PathStatus.STREAM_CODEC, CharacterPayload::origin,
            PathStatus.STREAM_CODEC, CharacterPayload::clazz,
            CharacterPayload::new);

    /** XP needed for the next level (0 at the cap) and unspent skill points. */
    public record PathStatus(long xpNeeded, int points) {
        public static final StreamCodec<ByteBuf, PathStatus> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, PathStatus::xpNeeded,
                ByteBufCodecs.VAR_INT, PathStatus::points,
                PathStatus::new);
    }

    @Override
    public Type<CharacterPayload> type() {
        return TYPE;
    }
}
