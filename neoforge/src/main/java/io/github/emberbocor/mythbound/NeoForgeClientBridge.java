package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import net.minecraft.network.Connection;
import io.github.emberbocor.mythbound.core.client.ClientPayloadHandler;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;

/** Client payload handlers; only class-loaded when a clientbound payload arrives (client side). */
final class NeoForgeClientBridge {
    private NeoForgeClientBridge() {
    }

    static void handle(DefinitionsPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(CharacterPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(FlightPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(CreativeArmorResult payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(RecoveryUpdate payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(EvolutionConsentResult payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(ResourcesPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(OpenScreenPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void handle(EvolutionPayload payload) {
        ClientPayloadHandler.handle(payload);
    }

    static void appearance(Connection connection, AppearancePayload payload) {
        AppearanceState.receive(connection, payload);
    }

    static void thrust(Connection connection, ThrustPayload payload) {
        AppearanceState.receive(connection, payload);
    }
}
