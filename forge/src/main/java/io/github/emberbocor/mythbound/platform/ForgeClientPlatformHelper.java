package io.github.emberbocor.mythbound.platform;

import io.github.emberbocor.mythbound.core.platform.ClientPlatformHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class ForgeClientPlatformHelper implements ClientPlatformHelper {
    @Override
    public boolean supportsCreativeArmor() {
        return ForgeNetwork.supportsCreativeArmor(net.minecraft.client.Minecraft.getInstance().getConnection().getConnection());
    }

    @Override
    public boolean supportsAppearance() {
        return ForgeNetwork.supportsAppearance(net.minecraft.client.Minecraft.getInstance().getConnection().getConnection());
    }

    @Override
    public boolean supportsConsent() {
        return ForgeNetwork.supportsConsent(net.minecraft.client.Minecraft.getInstance().getConnection().getConnection());
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ForgeNetwork.sendToServer(payload);
    }
}
