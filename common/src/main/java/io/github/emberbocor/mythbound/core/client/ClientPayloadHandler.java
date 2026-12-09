package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.screen.CharacterScreen;
import io.github.emberbocor.mythbound.core.client.screen.CreationScreen;
import io.github.emberbocor.mythbound.core.client.screen.RespecScreen;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import net.minecraft.client.Minecraft;

/** Handles server payloads on the client thread. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handle(DefinitionsPayload payload) {
        ClientState.setDefinitions(payload.definitions(), payload.settings());
        if (Minecraft.getInstance().screen instanceof CharacterScreen screen) {
            screen.refresh();
        }
    }

    public static void handle(CharacterPayload payload) {
        ClientState.setCharacter(payload);
        if (Minecraft.getInstance().screen instanceof CharacterScreen screen) {
            screen.refresh();
        } else if (Minecraft.getInstance().screen instanceof CreationScreen screen) {
            screen.characterUpdated();
        }
    }

    public static void handle(ResourcesPayload payload) {
        ClientState.setResources(payload.origin(), payload.clazz(), payload.cooldowns());
    }

    public static void handle(OpenScreenPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        switch (payload.kind()) {
            case CREATE -> {
                if (!(minecraft.screen instanceof CreationScreen)) {
                    minecraft.setScreen(new CreationScreen(CreationScreen.Mode.CREATE, false));
                }
            }
            case CHANGE_ORIGIN -> minecraft.setScreen(new CreationScreen(CreationScreen.Mode.ORIGIN, false));
            case CHANGE_CLASS -> minecraft.setScreen(new CreationScreen(CreationScreen.Mode.CLASS, false));
            case RESPEC -> minecraft.setScreen(new RespecScreen());
        }
    }

    static boolean hasPaths() {
        return !ClientState.definitions().paths(PathType.ORIGIN).isEmpty() && !ClientState.definitions().paths(PathType.CLASS).isEmpty();
    }
}
