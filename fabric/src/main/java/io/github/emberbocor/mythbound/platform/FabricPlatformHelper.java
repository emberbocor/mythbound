package io.github.emberbocor.mythbound.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.MythboundFabric;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.platform.PlatformHelper;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class FabricPlatformHelper implements PlatformHelper {
    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public CharacterData character(ServerPlayer player) {
        return player.getAttachedOrCreate(MythboundFabric.CHARACTER);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToTracking(net.minecraft.world.entity.Entity entity, CustomPacketPayload payload) {
        net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(entity).forEach(player -> ServerPlayNetworking.send(player, payload));
    }
}
