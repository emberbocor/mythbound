package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.screen.CharacterScreen;
import io.github.emberbocor.mythbound.core.client.screen.CreationScreen;
import io.github.emberbocor.mythbound.core.client.screen.EvolutionScreen;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.character.CharacterLogic;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.data.Evolution;
import io.github.emberbocor.mythbound.core.data.PathDefinition;
import io.github.emberbocor.mythbound.core.data.SkillNode;
import io.github.emberbocor.mythbound.core.data.SkillTree;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import io.github.emberbocor.mythbound.core.client.screen.RespecScreen;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import net.minecraft.client.Minecraft;

/** Handles server payloads on the client thread. */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {
    }

    public static void handle(DefinitionsPayload payload) {
        lateCompletion = null;
        ClientState.setDefinitions(payload.definitions(), payload.settings());
        if (Minecraft.getInstance().screen instanceof EvolutionScreen dialog) {
            dialog.definitionsChanged();
        }
        if (Minecraft.getInstance().screen instanceof CharacterScreen screen) {
            screen.refresh();
        }
    }

    public static void handle(CharacterPayload payload) {
        ClientState.setCharacter(payload);
        EvolutionScreen.characterUpdated();
        if (Minecraft.getInstance().screen instanceof CharacterScreen screen) {
            screen.refresh();
        } else if (Minecraft.getInstance().screen instanceof CreationScreen screen) {
            screen.characterUpdated();
        }
    }

    private static EvolutionConsentResult lateCompletion;

    public static void handle(EvolutionConsentResult payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (payload.phase() == EvolutionConsentResult.Phase.COMPLETED) {
            lateCompletion = minecraft.screen instanceof EvolutionScreen dialog && dialog.acceptsCompletion(payload)
                    ? null : payload;
        }
        if (minecraft.screen instanceof EvolutionScreen screen) {
            screen.receive(payload);
        }
    }

    public static void handle(RecoveryUpdate update) {
        RecoveryClient.receive(update);
    }

    public static void handle(CreativeArmorResult payload) {
        CreativeArmorClient.receive(payload);
    }

    public static void handle(FlightPayload payload) {
        ClientState.setFlight(payload);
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

    /** The player evolved or specialized: closes the character screen so the animation is seen, and plays it. */
    public static void handle(EvolutionPayload payload) {
        // COMPLETED precedes the unchanged P5 effects packet. Never close a newer screen for an old request.
        boolean late = lateCompletion != null && lateCompletion.path() == payload.path()
                && lateCompletion.node().equals(payload.node());
        lateCompletion = null;
        Minecraft minecraft = Minecraft.getInstance();
        SkillTree tree = ClientState.tree(payload.path());
        PathDefinition definition = ClientState.definition(payload.path());
        SkillNode node = tree == null ? null : tree.node(payload.node());
        if (!ClientConfig.evolutionAnimation() || definition == null || node == null || node.evolution().isEmpty()) {
            return;
        }
        if (!late && (minecraft.screen instanceof CharacterScreen || minecraft.screen instanceof EvolutionScreen)) {
            minecraft.setScreen(null);
        }
        Evolution evolution = node.evolution().get();
        String path = payload.path().getSerializedName();
        Identifier id = ClientState.character().path(payload.path()).id().orElse(Identifier.withDefaultNamespace("none"));
        String introKey = "mythbound.evolution_intro." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        Component intro = Component.translatable(I18n.exists(introKey) ? introKey : "mythbound.evolution_intro." + path);
        EvolutionOverlay.play(node.icon(), CharacterLogic.accentColor(evolution, definition, ClientState.definitions().resources()::get),
                payload.path() == PathType.ORIGIN, intro, Component.translatable("mythbound.evolution_title." + path, evolution.name()),
                Component.translatable("mythbound.evolution_subtitle", definition.name(), evolution.name()));
    }

    static boolean hasPaths() {
        return !ClientState.definitions().paths(PathType.ORIGIN).isEmpty() && !ClientState.definitions().paths(PathType.CLASS).isEmpty();
    }
}
