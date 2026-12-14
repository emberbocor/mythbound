package io.github.emberbocor.mythbound.core.platform;

import java.nio.file.Path;
import java.util.Optional;

import io.github.emberbocor.mythbound.core.character.CharacterData;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;

public interface PlatformHelper {
    Path configDirectory();

    /** The character stored on the player by the loader's player data storage. */
    CharacterData character(ServerPlayer player);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** P6a test: every player tracking the entity (not the entity itself). */
    void sendToTracking(net.minecraft.world.entity.Entity entity, CustomPacketPayload payload);

    /** The loader's swim speed attribute, if it has one. */
    default Optional<Holder<Attribute>> swimSpeedAttribute() {
        return Optional.empty();
    }
}
