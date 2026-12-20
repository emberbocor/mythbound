package io.github.emberbocor.mythbound.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.platform.PlatformHelper;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.common.ForgeMod;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

public final class ForgePlatformHelper implements PlatformHelper {
    @Override
    public RegistryFriendlyByteBuf creativeBuffer(RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
    }

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public CharacterData character(ServerPlayer player) {
        return ForgeCharacter.get(player);
    }

    @Override
    public boolean supportsCreativeArmor(ServerPlayer player) {
        return ForgeNetwork.supportsCreativeArmor(player.connection.getConnection());
    }

    @Override
    public boolean supportsThrust(ServerPlayer player) {
        return ForgeNetwork.supportsThrust(player.connection.getConnection());
    }

    @Override
    public boolean supportsAppearance(ServerPlayer player) {
        return ForgeNetwork.supportsAppearance(player.connection.getConnection());
    }

    @Override
    public boolean supportsConsent(ServerPlayer player) {
        return ForgeNetwork.supportsConsent(player.connection.getConnection());
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ForgeNetwork.sendToPlayer(player, payload);
    }

    @Override
    public Optional<Holder<Attribute>> swimSpeedAttribute() {
        return Optional.of(ForgeMod.SWIM_SPEED.getHolder().orElseThrow());
    }
}
