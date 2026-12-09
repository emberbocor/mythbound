package io.github.emberbocor.mythbound.platform;

import io.github.emberbocor.mythbound.core.platform.ClientPlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class ForgeClientPlatformHelper implements ClientPlatformHelper {
    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ForgeNetwork.sendToServer(payload);
    }
}
