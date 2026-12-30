package io.github.emberbocor.mythbound;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRenderEvents;
import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.client.render.appearance.DraconianHorns;
import io.github.emberbocor.mythbound.core.client.render.appearance.OriginAppearanceLayer;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.ClientPayloadHandler;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.server.packs.PackType;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.entity.EntityType;

public final class MythboundFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MythboundClient.init();
        LivingEntityFeatureRenderEvents.ALLOW_CAPE_RENDER.register(OriginAppearanceLayer::allowCape);
        ModelLayerRegistry.registerModelLayer(DraconianHorns.LAYER, DraconianHorns::createLayer);
        ModelLayerRegistry.registerModelLayer(DraconianHorns.INFERNAL_LAYER, DraconianHorns::infernal);
        ModelLayerRegistry.registerModelLayer(DraconianHorns.VOIDSCALE_LAYER, DraconianHorns::voidscale);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (type == EntityType.PLAYER && renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new OriginAppearanceLayer(avatar, context.getModelSet(), context.getEquipmentAssets(),
                        context.getEquipmentRenderer()));
            }
        });
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(OriginAppearances.ID, OriginAppearances.INSTANCE);
        KeyBindings.create(KeyMapping.Category.register(KeyBindings.CATEGORY)).forEach(KeyMappingHelper::registerKeyMapping);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Mythbound.id("hud"), Hud::render);
        HudElementRegistry.attachElementAfter(Mythbound.id("hud"), Mythbound.id("evolution"), EvolutionOverlay::render);
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> AppearanceState.removed(entity));
        ClientTickEvents.END_CLIENT_TICK.register(client -> MythboundClient.tick());
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> CharacterButton.attach(screen, Screens.getWidgets(screen)::add));
        ClientPlayNetworking.registerGlobalReceiver(DefinitionsPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(CharacterPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(FlightPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(CreativeArmorResult.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(RecoveryUpdate.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(EvolutionConsentResult.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(AppearancePayload.TYPE, (payload, context) -> {
            var listener = context.client().getConnection();
            if (listener != null && context.responseSender() == ClientPlayNetworking.getSender()) {
                AppearanceState.receive(listener.getConnection(), payload);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ThrustPayload.TYPE, (payload, context) -> {
            var listener = context.client().getConnection();
            if (listener != null && context.responseSender() == ClientPlayNetworking.getSender()) {
                AppearanceState.receive(listener.getConnection(), payload);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ResourcesPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(OpenScreenPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(EvolutionPayload.TYPE, (payload, context) -> ClientPayloadHandler.handle(payload));
    }
}
