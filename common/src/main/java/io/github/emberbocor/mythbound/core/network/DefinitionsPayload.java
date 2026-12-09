package io.github.emberbocor.mythbound.core.network;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.data.DefinitionSet;
import io.github.emberbocor.mythbound.core.data.ServerSettings;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: all definitions and the settings the client needs; on join and after /reload. */

public record DefinitionsPayload(DefinitionSet definitions, ServerSettings settings) implements CustomPacketPayload {
    public static final Type<DefinitionsPayload> TYPE = new Type<>(Mythbound.id("definitions"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DefinitionsPayload> STREAM_CODEC = StreamCodec.composite(
            DefinitionSet.STREAM_CODEC, DefinitionsPayload::definitions,
            ServerSettings.STREAM_CODEC.cast(), DefinitionsPayload::settings,
            DefinitionsPayload::new);

    @Override
    public Type<DefinitionsPayload> type() {
        return TYPE;
    }
}
