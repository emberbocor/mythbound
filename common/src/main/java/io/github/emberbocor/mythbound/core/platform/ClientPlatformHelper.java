package io.github.emberbocor.mythbound.core.platform;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public interface ClientPlatformHelper {
    boolean supportsConsent();

    default boolean supportsCreativeArmor() {
        return true;
    }

    default boolean supportsRecovery() {
        return supportsCreativeArmor();
    }

    void sendToServer(CustomPacketPayload payload);
}
