package io.github.emberbocor.mythbound.platform;

import io.github.emberbocor.mythbound.core.platform.ClientPlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class NeoForgeClientPlatformHelper implements ClientPlatformHelper {
    @Override
    public boolean supportsAppearance() {
        return net.minecraft.client.Minecraft.getInstance().getConnection().hasChannel(io.github.emberbocor.mythbound.core.network.SetAppearancePayload.TYPE);
    }

    @Override
    public boolean supportsConsent() {
        return net.minecraft.client.Minecraft.getInstance().getConnection().hasChannel(io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest.TYPE);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPacketDistributor.sendToServer(payload);
    }
}
