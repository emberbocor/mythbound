package io.github.emberbocor.mythbound.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.platform.PlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.common.ForgeMod;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

public final class ForgePlatformHelper implements PlatformHelper {
    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public CharacterData character(ServerPlayer player) {
        return ForgeCharacter.get(player);
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ForgeNetwork.sendToPlayer(player, payload);
    }

    @Override
    public void sendToTracking(net.minecraft.world.entity.Entity entity, CustomPacketPayload payload) {
        ForgeNetwork.sendToTracking(entity, payload);
    }

    @Override
    public Optional<Holder<Attribute>> swimSpeedAttribute() {
        return Optional.of(ForgeMod.SWIM_SPEED.getHolder().orElseThrow());
    }
}
