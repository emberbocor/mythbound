package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;

final class MythboundForgeClient {
    private MythboundForgeClient() {
    }

    static void register() {
        MythboundClient.init();
        RegisterKeyMappingsEvent.BUS.addListener(event -> KeyBindings.create(KeyMapping.Category.register(KeyBindings.CATEGORY)).forEach(event::register));
        AddGuiOverlayLayersEvent.BUS.addListener(event -> event.getLayeredDraw()
                .addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, Mythbound.id("hud"), ForgeLayeredDraw.HOTBAR_AND_DECOS, Hud::render)
                .addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, Mythbound.id("evolution"), Mythbound.id("hud"), EvolutionOverlay::render));
        net.minecraftforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions.BUS.addListener(event -> {
            event.registerLayerDefinition(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::draconian);
            event.registerLayerDefinition(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN_WINGS, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::wings);
        });
        net.minecraftforge.client.event.EntityRenderersEvent.AddLayers.BUS.addListener(event -> {
            for (net.minecraft.world.entity.player.PlayerModelType type : event.getModelTypes()) {
                if (event.getPlayerRenderer(type) instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> renderer) {
                    renderer.addLayer(new io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceLayer(renderer, event.getEntityModels(), event.getContext().getEquipmentAssets()));
                }
            }
        });
        net.minecraftforge.client.event.RenderAvatarEvent.Pre.BUS.addListener(event -> {
            event.getState().showCape = event.getState().showCape && io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceClient.allowCape(event.getState());
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> MythboundClient.tick());
        ScreenEvent.Init.Post.BUS.addListener(event -> CharacterButton.attach(event.getScreen(), event::addListener));
    }
}
