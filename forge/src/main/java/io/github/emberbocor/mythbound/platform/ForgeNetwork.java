package io.github.emberbocor.mythbound.platform;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.character.AppearanceSync;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.network.SetAppearancePayload;
import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.client.ClientPayloadHandler;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.CreateCharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import io.github.emberbocor.mythbound.core.network.ServerPayloadHandler;
import io.github.emberbocor.mythbound.core.network.SetSlotPayload;
import io.github.emberbocor.mythbound.core.network.UnlockNodePayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest;
import io.github.emberbocor.mythbound.core.network.RecoveryReply;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest;
import io.github.emberbocor.mythbound.core.network.UseSkillPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;

public final class ForgeNetwork {
    private static final int PROTOCOL_VERSION = 1;

    private static Channel<CustomPacketPayload> channel;

    private static Channel<CustomPacketPayload> consent;
    private static Channel<CustomPacketPayload> appearance;
    private static Channel<CustomPacketPayload> thrust;

    private ForgeNetwork() {
    }

    public static void register() {
        channel = ChannelBuilder.named(Mythbound.id("main"))
                .networkProtocolVersion(PROTOCOL_VERSION)
                .payloadChannel()
                .play()
                .clientbound()
                .addMain(DefinitionsPayload.TYPE, DefinitionsPayload.STREAM_CODEC, (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(CharacterPayload.TYPE, CharacterPayload.STREAM_CODEC.cast(), (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(FlightPayload.TYPE, FlightPayload.STREAM_CODEC.cast(), (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(ResourcesPayload.TYPE, ResourcesPayload.STREAM_CODEC.cast(), (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(OpenScreenPayload.TYPE, OpenScreenPayload.STREAM_CODEC.cast(), (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(EvolutionPayload.TYPE, EvolutionPayload.STREAM_CODEC.cast(), (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(CreativeArmorResult.TYPE, CreativeArmorResult.STREAM_CODEC, (payload, context) -> ClientPayloadHandler.handle(payload))
                .addMain(RecoveryUpdate.TYPE, RecoveryUpdate.STREAM_CODEC, (payload, context) -> ClientPayloadHandler.handle(payload))
                .serverbound()
                .addMain(CreateCharacterPayload.TYPE, CreateCharacterPayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(UnlockNodePayload.TYPE, UnlockNodePayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(SetSlotPayload.TYPE, SetSlotPayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(UseSkillPayload.TYPE, UseSkillPayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(ChangeChoicePayload.TYPE, ChangeChoicePayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(CreativeArmorRequest.TYPE, CreativeArmorRequest.STREAM_CODEC, (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .addMain(RecoveryReply.TYPE, RecoveryReply.STREAM_CODEC, (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .build();
        consent = ChannelBuilder.named(Mythbound.id("evolution_consent"))
                .networkProtocolVersion(PROTOCOL_VERSION).optional()
                .payloadChannel().play()
                .clientbound()
                .addMain(EvolutionConsentResult.TYPE, EvolutionConsentResult.STREAM_CODEC,
                        (payload, context) -> ClientPayloadHandler.handle(payload))
                .serverbound()
                .addMain(EvolutionConsentRequest.TYPE, EvolutionConsentRequest.STREAM_CODEC, (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .build();
        appearance = ChannelBuilder.named(Mythbound.id("origin_appearance"))
                .networkProtocolVersion(PROTOCOL_VERSION).optional()
                .payloadChannel().play()
                .clientbound()
                .addMain(AppearancePayload.TYPE, AppearancePayload.STREAM_CODEC.cast(),
                        (payload, context) -> AppearanceState.receive(context.getConnection(), payload))
                .serverbound()
                .addMain(SetAppearancePayload.TYPE, SetAppearancePayload.STREAM_CODEC.cast(), (payload, context) -> {
                    ServerPlayer player = context.getSender();
                    if (player != null) {
                        AppearanceSync.handle(player, payload);
                    }
                })
                .build();
        thrust = ChannelBuilder.named(Mythbound.id("thrust_status"))
                .networkProtocolVersion(PROTOCOL_VERSION).optional()
                .payloadChannel().play().clientbound()
                .addMain(ThrustPayload.TYPE, ThrustPayload.STREAM_CODEC.cast(),
                        (payload, context) -> AppearanceState.receive(context.getConnection(), payload))
                .build();
    }

    public static boolean supportsThrust(net.minecraft.network.Connection connection) {
        return connection.isMemoryConnection() || thrust.isRemotePresent(connection);
    }

    public static boolean supportsAppearance(net.minecraft.network.Connection connection) {
        return connection.isMemoryConnection() || appearance.isRemotePresent(connection);
    }

    public static boolean supportsConsent(net.minecraft.network.Connection connection) {
        return connection.isMemoryConnection() || consent.isRemotePresent(connection);
    }

    public static boolean supportsCreativeArmor(net.minecraft.network.Connection connection) {
        return connection.isMemoryConnection() || channel.isRemotePresent(connection);
    }

    public static void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        if (payload instanceof ThrustPayload) {
            thrust.send(payload, PacketDistributor.PLAYER.with(player));
            return;
        }
        (payload instanceof AppearancePayload ? appearance : payload instanceof EvolutionConsentResult ? consent : channel)
                .send(payload, PacketDistributor.PLAYER.with(player));
    }

    public static void sendToServer(CustomPacketPayload payload) {
        (payload instanceof SetAppearancePayload ? appearance : payload instanceof EvolutionConsentRequest ? consent : channel)
                .send(payload, PacketDistributor.SERVER.noArg());
    }
}
