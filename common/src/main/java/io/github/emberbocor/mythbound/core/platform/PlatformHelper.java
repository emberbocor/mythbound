package io.github.emberbocor.mythbound.core.platform;

import java.nio.file.Path;

import io.github.emberbocor.mythbound.core.character.CharacterData;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public interface PlatformHelper {
    Path configDirectory();

    /** The character stored on the player by the loader's player data storage. */
    CharacterData character(ServerPlayer player);

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);
}
