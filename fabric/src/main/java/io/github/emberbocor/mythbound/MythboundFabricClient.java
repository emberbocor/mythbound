package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.client.ClientPayloadHandler;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;

public final class MythboundFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MythboundClient.init();
        KeyBindings.create(KeyMapping.Category.register(KeyBindings.CATEGORY)).forEach(KeyMappingHelper::registerKeyMapping);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Mythbound.id("hud"), Hud::render);
        HudElementRegistry.attachElementAfter(Mythbound.id("hud"), Mythbound.id("evolution"), EvolutionOverlay::render);
        net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::draconian);
        net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN_WINGS, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::wings);
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (type == net.minecraft.world.entity.EntityType.PLAYER && renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
                helper.register(new io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceLayer(avatar, context.getModelSet(), context.getEquipmentAssets()));
            }
        });
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRenderEvents.ALLOW_CAPE_RENDER.register(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceClient::allowCape);
        ClientPlayNetworking.registerGlobalReceiver(io.github.emberbocor.mythbound.core.network.AppearancePayload.TYPE, (payload, context) -> io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceClient.handle(payload));
        ClientTickEvents.END_CLIENT_TICK.register(client -> MythboundClient.tick());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> CharacterButton.attach(screen, Screens.getWidgets(screen)::add));
        ClientPlayNetworking.registerGlobalReceiver(DefinitionsPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(CharacterPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(ResourcesPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenScreenPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(EvolutionPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
    }
}
