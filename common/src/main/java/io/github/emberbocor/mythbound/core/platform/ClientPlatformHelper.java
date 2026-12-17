package io.github.emberbocor.mythbound.core.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface ClientPlatformHelper {
    default boolean supportsCreativeArmor() {
        return true;
    }

    void sendToServer(CustomPacketPayload payload);
}
