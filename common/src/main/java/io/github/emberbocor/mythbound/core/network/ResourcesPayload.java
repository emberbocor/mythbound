package io.github.emberbocor.mythbound.core.network;

import java.util.HashMap;
import java.util.Map;

import io.github.emberbocor.mythbound.Mythbound;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client, only to the owner: resource bar values and remaining cooldowns. */

public record ResourcesPayload(float origin, float clazz, Map<String, Integer> cooldowns) implements CustomPacketPayload {
    public static final Type<ResourcesPayload> TYPE = new Type<>(Mythbound.id("resources"));
    public static final StreamCodec<ByteBuf, ResourcesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, ResourcesPayload::origin,
            ByteBufCodecs.FLOAT, ResourcesPayload::clazz,
            ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), ResourcesPayload::cooldowns,
            ResourcesPayload::new);

    @Override
    public Type<ResourcesPayload> type() {
        return TYPE;
    }
}
