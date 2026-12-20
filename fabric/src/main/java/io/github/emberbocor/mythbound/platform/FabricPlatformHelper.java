package io.github.emberbocor.mythbound.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.MythboundFabric;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.platform.PlatformHelper;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class FabricPlatformHelper implements PlatformHelper {
    @Override
    public RegistryFriendlyByteBuf creativeBuffer(RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    }

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public CharacterData character(ServerPlayer player) {
        return player.getAttachedOrCreate(MythboundFabric.CHARACTER);
    }

    @Override
    public boolean supportsCreativeArmor(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, io.github.emberbocor.mythbound.core.network.CreativeArmorResult.TYPE);
    }

    @Override
    public boolean supportsRecovery(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, io.github.emberbocor.mythbound.core.network.RecoveryUpdate.TYPE);
    }

    @Override
    public boolean supportsThrust(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, io.github.emberbocor.mythbound.core.network.ThrustPayload.TYPE);
    }

    @Override
    public boolean supportsAppearance(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, io.github.emberbocor.mythbound.core.network.AppearancePayload.TYPE);
    }

    @Override
    public boolean supportsConsent(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.TYPE);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }
}
