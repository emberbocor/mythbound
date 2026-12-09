package io.github.emberbocor.mythbound.core.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface ClientPlatformHelper {
    void sendToServer(CustomPacketPayload payload);
}
