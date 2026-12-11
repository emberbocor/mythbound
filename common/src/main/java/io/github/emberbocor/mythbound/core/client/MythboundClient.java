package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.screen.CharacterScreen;
import io.github.emberbocor.mythbound.core.client.screen.CreationScreen;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.network.UseSkillPayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.Minecraft;

/** Client entry points called by each loader. */
public final class MythboundClient {
    private MythboundClient() {
    }

    public static void init() {
        ClientConfig.load();
        MythboundEvents.clientDrawTime = player -> player == Minecraft.getInstance().player ? ClientState.drawTimeMultiplier() : 1.0;
        MythboundEvents.clientSwimSpeed = player -> player == Minecraft.getInstance().player ? ClientState.swimSpeedMultiplier() : 1.0;
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        if (!minecraft.isPaused()) {
            ClientState.tickCooldowns();
        }
        NightSight.tick(minecraft);
        if (KeyBindings.characterScreen() == null || !ClientState.received()) {
            return;
        }
        boolean created = ClientState.character().created();
        if (!created && minecraft.screen == null && minecraft.player.isAlive() && ClientPayloadHandler.hasPaths()) {
            minecraft.setScreen(new CreationScreen(CreationScreen.Mode.CREATE, false));
            return;
        }
        while (KeyBindings.characterScreen().consumeClick()) {
            if (created && minecraft.screen == null) {
                minecraft.setScreen(new CharacterScreen());
            }
        }
        for (PathType path : PathType.values()) {
            for (int i = 0; i < io.github.emberbocor.mythbound.core.character.PathProgress.MAX_SLOTS; i++) {
                while (KeyBindings.slot(path, i).consumeClick()) {
                    if (created && i < ClientState.settings().slots(path)) {
                        ClientServices.PLATFORM.sendToServer(new UseSkillPayload(path, i));
                    }
                }
            }
        }
    }
}
