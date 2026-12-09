package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.client.Hud;
import io.github.emberbocor.mythbound.core.client.KeyBindings;
import io.github.emberbocor.mythbound.core.client.MythboundClient;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;

final class MythboundForgeClient {
    private MythboundForgeClient() {
    }

    static void register() {
        MythboundClient.init();
        RegisterKeyMappingsEvent.BUS.addListener(event -> KeyBindings.create(KeyMapping.Category.register(KeyBindings.CATEGORY)).forEach(event::register));
        AddGuiOverlayLayersEvent.BUS.addListener(event -> event.getLayeredDraw()
                .addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, Mythbound.id("hud"), ForgeLayeredDraw.HOTBAR_AND_DECOS, Hud::render));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> MythboundClient.tick());
    }
}
