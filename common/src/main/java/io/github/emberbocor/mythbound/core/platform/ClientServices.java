package io.github.emberbocor.mythbound.core.platform;

public final class ClientServices {
    public static final ClientPlatformHelper PLATFORM = Services.load(ClientPlatformHelper.class);

    private ClientServices() {
    }
}
