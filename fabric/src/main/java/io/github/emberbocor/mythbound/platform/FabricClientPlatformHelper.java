package io.github.emberbocor.mythbound.platform;

import io.github.emberbocor.mythbound.core.platform.ClientPlatformHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class FabricClientPlatformHelper implements ClientPlatformHelper {
    @Override
    public boolean supportsCreativeArmor() {
        return ClientPlayNetworking.canSend(io.github.emberbocor.mythbound.core.network.CreativeArmorRequest.TYPE);
    }

    @Override
    public boolean supportsRecovery() {
        return ClientPlayNetworking.canSend(io.github.emberbocor.mythbound.core.network.RecoveryReply.TYPE);
    }

    @Override
    public boolean supportsAppearance() {
        return ClientPlayNetworking.canSend(io.github.emberbocor.mythbound.core.network.SetAppearancePayload.TYPE);
    }

    @Override
    public boolean supportsConsent() {
        return ClientPlayNetworking.canSend(io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest.TYPE);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
