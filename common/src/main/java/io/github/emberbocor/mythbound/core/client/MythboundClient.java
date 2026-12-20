package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.client.render.appearance.WingMotion;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.ArmorTransactions;
import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.WingsAbility;
import io.github.emberbocor.mythbound.core.ability.runtime.FlightState;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.client.screen.CharacterScreen;
import io.github.emberbocor.mythbound.core.client.screen.CreationScreen;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.network.UseSkillPayload;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;

/** Client entry points called by each loader. */
public final class MythboundClient {
    private MythboundClient() {
    }

    public static void init() {
        ClientConfig.load();
        MythboundEvents.clientArmorUse = ArmorUse::defer;
        ArmorTransactions.clientNaturalWings = player -> player == Minecraft.getInstance().player && ClientState.flight().natural();
        MythboundEvents.clientDrawTime = player -> player == Minecraft.getInstance().player ? ClientState.drawTimeMultiplier() : 1.0;
        MythboundEvents.clientSwimSpeed = player -> player == Minecraft.getInstance().player ? ClientState.swimSpeedMultiplier() : 1.0;
        MythboundEvents.clientCanGlide = player -> player == Minecraft.getInstance().player && !player.onGround() && !player.isPassenger()
                && !player.isInWater() && !player.hasEffect(MobEffects.LEVITATION)
                && (ClientState.flight().natural() && FlightState.canFly(player)
                || ClientState.flight().climb().filter(c -> c.wings().mode() == WingsAbility.Mode.LEGACY).isPresent());
        MythboundEvents.clientLavaSwim = player -> player == Minecraft.getInstance().player ? ClientState.lavaSwim() : null;
    }

    public static void tick() {
        CreativeArmorClient.tick();
        RecoveryClient.tick();
        AppearanceState.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            if (ClientState.received() && minecraft.getConnection() == null) {
                ClientState.reset();
            }
            return;
        }
        if (!minecraft.isPaused()) {
            ClientState.tickCooldowns();
        }
        NightSight.tick(minecraft);
        if (!minecraft.isPaused()) {
            WingMotion.tick(minecraft, thrusting(minecraft.player));
            wings(minecraft.player);
        }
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

    public static boolean thrusting(LocalPlayer player) {
        var climb = ClientState.flight().climb().orElse(null);
        return climb != null && climb.wings().mode() == WingsAbility.Mode.THRUST && climb.wings().thrust() > 0
                && climb.wings().climbFactor(player, player.input.keyPresses.forward()) > 0
                && ClientState.character().path(climb.path()).resource() > 0;
    }

    /** Wings climb and stall: the client moves its own player; the server only pays the resource. */
    private static void wings(LocalPlayer player) {
        if (player.isFallFlying()) {
            ClientState.flight().climb().ifPresent(climb -> climb.wings().move(player, player.input.keyPresses.forward(),
                    ClientState.character().path(climb.path()).resource() > 0));
        }
    }
}
