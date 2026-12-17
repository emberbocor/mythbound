package io.github.emberbocor.mythbound.core.network;

import java.util.UUID;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

public record EvolutionConsentResult(long dialog, long request, PathType path, String node, UUID token,
                                     Phase phase, Kind kind, ItemStack preview) implements CustomPacketPayload {
    public enum Phase { OFFER, READY, REJECTED, COMPLETED }
    public enum Kind { NORMAL, SACRIFICE, BLOCKED, NOT_READY, INVALID }

    public static final Type<EvolutionConsentResult> TYPE = new Type<>(Mythbound.id("evolution_consent_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EvolutionConsentResult> STREAM_CODEC = StreamCodec.of(
            (buf, value) -> {
                buf.writeLong(value.dialog);
                buf.writeLong(value.request);
                buf.writeEnum(value.path);
                buf.writeUtf(value.node, 64);
                buf.writeUUID(value.token);
                buf.writeEnum(value.phase);
                buf.writeEnum(value.kind);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, value.preview);
            }, buf -> new EvolutionConsentResult(buf.readLong(), buf.readLong(), buf.readEnum(PathType.class),
                    buf.readUtf(64), buf.readUUID(), buf.readEnum(Phase.class), buf.readEnum(Kind.class),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf)));

    @Override
    public Type<EvolutionConsentResult> type() {
        return TYPE;
    }
}
