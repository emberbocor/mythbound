package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Mythbound.MODID, dist = Dist.CLIENT)
public final class MythboundNeoForgeClient {
    /**
     * P6a test: renderer type for the render state modifier. registerAvatarEntityModifier only exists from 26.1.2, and the
     * bound check refuses AvatarRenderer with a concrete player type, so the modifier is on every living renderer.
     */
    private static final class LivingRendererType extends com.google.common.reflect.TypeToken<
            net.minecraft.client.renderer.entity.LivingEntityRenderer<net.minecraft.world.entity.LivingEntity,
                    net.minecraft.client.renderer.entity.state.LivingEntityRenderState, ?>> {
        private static final long serialVersionUID = 1L;
    }

    public MythboundNeoForgeClient(IEventBus modEventBus) {
        MythboundClient.init();
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> {
            KeyMapping.Category category = new KeyMapping.Category(KeyBindings.CATEGORY);
            event.registerCategory(category);
            KeyBindings.create(category).forEach(event::register);
        });
        modEventBus.addListener((RegisterGuiLayersEvent event) -> {
            event.registerAbove(VanillaGuiLayers.HOTBAR, Mythbound.id("hud"), Hud::render);
            event.registerAbove(Mythbound.id("hud"), Mythbound.id("evolution"), EvolutionOverlay::render);
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::draconian);
            event.registerLayerDefinition(io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels.DRACONIAN_WINGS, io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceModels::wings);
        });
        modEventBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) -> {
            for (net.minecraft.world.entity.player.PlayerModelType type : event.getSkins()) {
                net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.player.AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
                if (renderer != null) {
                    renderer.addLayer(new io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceLayer(renderer, event.getEntityModels(), event.getContext().getEquipmentAssets()));
                }
                net.minecraft.client.renderer.entity.player.AvatarRenderer<net.minecraft.client.entity.ClientMannequin> mannequin = event.getMannequinRenderer(type);
                if (mannequin != null) {
                    mannequin.addLayer(new io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceLayer(mannequin, event.getEntityModels(), event.getContext().getEquipmentAssets()));
                }
            }
        });
        modEventBus.addListener((net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) ->
                event.<net.minecraft.world.entity.LivingEntity, net.minecraft.client.renderer.entity.state.LivingEntityRenderState>registerEntityModifier(
                        new LivingRendererType(), (entity, state) -> {
                            if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar) {
                                avatar.showCape = avatar.showCape && io.github.emberbocor.mythbound.core.client.render.appearance.AppearanceClient.allowCape(avatar);
                            }
                        }));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> MythboundClient.tick());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> CharacterButton.attach(event.getScreen(), event::addListener));
    }
}
