package io.github.emberbocor.mythbound;

import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.client.render.EvolutionOverlay;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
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
    public MythboundNeoForgeClient(IEventBus modEventBus) {
        MythboundClient.init();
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
