package io.github.emberbocor.mythbound.core.platform;

import java.nio.file.Path;
import java.util.Optional;

import io.github.emberbocor.mythbound.core.character.CharacterData;
import net.minecraft.core.Holder;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;

public interface PlatformHelper {
    boolean supportsThrust(ServerPlayer player);

    boolean supportsAppearance(ServerPlayer player);

    boolean supportsConsent(ServerPlayer player);

    default boolean supportsCreativeArmor(ServerPlayer player) {
        return true;
    }

    default boolean supportsRecovery(ServerPlayer player) {
        return supportsCreativeArmor(player);
    }

    RegistryFriendlyByteBuf creativeBuffer(RegistryAccess registries);

    Path configDirectory();

    /** The character stored on the player by the loader's player data storage. */
    CharacterData character(ServerPlayer player);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** The loader's swim speed attribute, if it has one. */
    default Optional<Holder<Attribute>> swimSpeedAttribute() {
        return Optional.empty();
    }
}
