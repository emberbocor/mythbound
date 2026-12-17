package io.github.emberbocor.mythbound.core.network;

import java.util.UUID;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record EvolutionConsentRequest(long dialog, long request, PathType path, String node, UUID token,
                                      Action action) implements CustomPacketPayload {
    public enum Action { REQUEST, START, CANCEL, CONFIRM }

    public static final UUID NONE = new UUID(0, 0);
    public static final Type<EvolutionConsentRequest> TYPE = new Type<>(Mythbound.id("evolution_consent_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EvolutionConsentRequest> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> {
                buf.writeLong(value.dialog);
                buf.writeLong(value.request);
                buf.writeEnum(value.path);
                buf.writeUtf(value.node, 64);
                buf.writeUUID(value.token);
                buf.writeEnum(value.action);
            }, buf -> new EvolutionConsentRequest(buf.readLong(), buf.readLong(), buf.readEnum(PathType.class),
                    buf.readUtf(64), buf.readUUID(), buf.readEnum(Action.class)));

    @Override
    public Type<EvolutionConsentRequest> type() {
        return TYPE;
    }
}
