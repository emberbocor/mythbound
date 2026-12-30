package io.github.emberbocor.mythbound;

import net.minecraftforge.client.event.RenderAvatarEvent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.render.appearance.DraconianHorns;
import io.github.emberbocor.mythbound.core.client.render.appearance.OriginAppearanceLayer;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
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
        RenderAvatarEvent.Pre.BUS.addListener(event -> {
            var state = event.getState();
            state.showCape = state.showCape && OriginAppearanceLayer.allowCape(state);
        });
        EntityRenderersEvent.RegisterLayerDefinitions.BUS.addListener(event -> {
            event.registerLayerDefinition(DraconianHorns.LAYER, DraconianHorns::createLayer);
            event.registerLayerDefinition(DraconianHorns.INFERNAL_LAYER, DraconianHorns::infernal);
            event.registerLayerDefinition(DraconianHorns.VOIDSCALE_LAYER, DraconianHorns::voidscale);
        });
        EntityRenderersEvent.AddLayers.BUS.addListener(event -> {
            for (var type : event.getModelTypes()) {
                if (event.getPlayerRenderer(type) instanceof AvatarRenderer<?> renderer) {
                    renderer.addLayer(new OriginAppearanceLayer(renderer, event.getEntityModels(), event.getContext().getEquipmentAssets(),
                        event.getContext().getEquipmentRenderer()));
                }
            }
        });
        EntityLeaveLevelEvent.BUS.addListener(event -> {
            if (event.getLevel().isClientSide()) {
                AppearanceState.removed(event.getEntity());
            }
        });
        RegisterClientReloadListenersEvent.BUS.addListener(event -> event.registerReloadListener(OriginAppearances.INSTANCE));
        RegisterKeyMappingsEvent.BUS.addListener(event -> KeyBindings.create(KeyMapping.Category.register(KeyBindings.CATEGORY)).forEach(event::register));
        AddGuiOverlayLayersEvent.BUS.addListener(event -> event.getLayeredDraw()
                .addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, Mythbound.id("hud"), ForgeLayeredDraw.HOTBAR_AND_DECOS, Hud::render)
                .addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, Mythbound.id("evolution"), Mythbound.id("hud"), EvolutionOverlay::render));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> MythboundClient.tick());
        ScreenEvent.Init.Post.BUS.addListener(event -> CharacterButton.attach(event.getScreen(), event::addListener));
    }
}
