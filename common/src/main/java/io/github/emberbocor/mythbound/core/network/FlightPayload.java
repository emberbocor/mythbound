package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.ability.WingsAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Effective flight abilities, including temporary passives, for the owner only. */
public record FlightPayload(boolean natural, Optional<Climb> climb) implements CustomPacketPayload {
    public static final FlightPayload NONE = new FlightPayload(false, Optional.empty());
    public static final Type<FlightPayload> TYPE = new Type<>(Mythbound.id("flight"));
    public static final StreamCodec<ByteBuf, FlightPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, FlightPayload::natural,
            ByteBufCodecs.optional(Climb.STREAM_CODEC), FlightPayload::climb,
            FlightPayload::new);

    public record Climb(PathType path, WingsAbility wings) {
        static final StreamCodec<ByteBuf, Climb> STREAM_CODEC = StreamCodec.composite(
                PathType.STREAM_CODEC, Climb::path,
                ByteBufCodecs.fromCodec(WingsAbility.CODEC.codec()), Climb::wings,
                Climb::new);
    }

    @Override
    public Type<FlightPayload> type() {
        return TYPE;
    }
}
