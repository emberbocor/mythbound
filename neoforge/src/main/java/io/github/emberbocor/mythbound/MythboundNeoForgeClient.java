package io.github.emberbocor.mythbound;

import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import com.google.common.reflect.TypeToken;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.render.appearance.DraconianHorns;
import io.github.emberbocor.mythbound.core.client.render.appearance.OriginAppearanceLayer;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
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
    // The avatar-specific registration API is not available across the 26.1 minimum pins.
    private static final class LivingType extends TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>> {
        private static final long serialVersionUID = 1L;
    }

    public MythboundNeoForgeClient(IEventBus modEventBus) {
        MythboundClient.init();
        OriginAppearanceLayer.setLayerTintCheck((stack, layers) -> {
            var extensions = IClientItemExtensions.of(stack);
            int fallback = extensions.getDefaultDyeColor(stack);
            for (int i = 0; i < layers.size(); i++) {
                if (extensions.getArmorLayerTintColor(stack, layers.get(i), i, fallback) != 0) {
                    return true;
                }
            }
            return false;
        });
        modEventBus.addListener((RegisterRenderStateModifiersEvent event) ->
                event.<LivingEntity, LivingEntityRenderState>registerEntityModifier(new LivingType(), (entity, state) -> {
                    if (state instanceof AvatarRenderState avatar && avatar.showCape) {
                        avatar.showCape = OriginAppearanceLayer.allowCape(avatar);
                    }
                }));
        modEventBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event) -> {
            event.registerLayerDefinition(DraconianHorns.LAYER, DraconianHorns::createLayer);
            event.registerLayerDefinition(DraconianHorns.INFERNAL_LAYER, DraconianHorns::infernal);
            event.registerLayerDefinition(DraconianHorns.VOIDSCALE_LAYER, DraconianHorns::voidscale);
        });
        modEventBus.addListener((EntityRenderersEvent.AddLayers event) -> {
            for (var type : event.getSkins()) {
                AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
                if (renderer != null) {
                    renderer.addLayer(new OriginAppearanceLayer(renderer, event.getEntityModels(), event.getContext().getEquipmentAssets(),
                        event.getContext().getEquipmentRenderer()));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityLeaveLevelEvent event) -> {
            if (event.getLevel().isClientSide()) {
                AppearanceState.removed(event.getEntity());
            }
        });
        modEventBus.addListener((AddClientReloadListenersEvent event) -> event.addListener(OriginAppearances.ID, OriginAppearances.INSTANCE));
        modEventBus.addListener((RegisterKeyMappingsEvent event) -> {
            KeyMapping.Category category = new KeyMapping.Category(KeyBindings.CATEGORY);
            event.registerCategory(category);
            KeyBindings.create(category).forEach(event::register);
        });
        modEventBus.addListener((RegisterGuiLayersEvent event) -> {
            event.registerAbove(VanillaGuiLayers.HOTBAR, Mythbound.id("hud"), Hud::render);
            event.registerAbove(Mythbound.id("hud"), Mythbound.id("evolution"), EvolutionOverlay::render);
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> MythboundClient.tick());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post event) -> CharacterButton.attach(event.getScreen(), event::addListener));
    }
}
