package io.github.emberbocor.mythbound.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.MythboundNeoForge;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.platform.PlatformHelper;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.common.NeoForgeMod;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

public final class NeoForgePlatformHelper implements PlatformHelper {
    @Override
    public RegistryFriendlyByteBuf creativeBuffer(RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
    }

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public CharacterData character(ServerPlayer player) {
        return player.getData(MythboundNeoForge.CHARACTER);
    }

    @Override
    public boolean supportsThrust(ServerPlayer player) {
        return player.connection.hasChannel(io.github.emberbocor.mythbound.core.network.ThrustPayload.TYPE);
    }

    @Override
    public boolean supportsAppearance(ServerPlayer player) {
        return player.connection.hasChannel(io.github.emberbocor.mythbound.core.network.AppearancePayload.TYPE);
    }

    @Override
    public boolean supportsConsent(ServerPlayer player) {
        return player.connection.hasChannel(io.github.emberbocor.mythbound.core.network.EvolutionConsentResult.TYPE);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public Optional<Holder<Attribute>> swimSpeedAttribute() {
        return Optional.of(NeoForgeMod.SWIM_SPEED);
    }
}
