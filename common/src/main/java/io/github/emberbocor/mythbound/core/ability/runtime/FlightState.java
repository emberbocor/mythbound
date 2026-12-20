package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.NaturalWingsAbility;
import io.github.emberbocor.mythbound.core.ability.WingsAbility;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.platform.Services;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Flight rights, the current glide and the launch cooldown have different lifetimes. */
public final class FlightState {
    private FlightPayload effective = FlightPayload.NONE;
    @Nullable
    private FlightPayload sent;
    private boolean naturalGlide;
    @Nullable
    private Launch launch;

    private record Launch(PathType path, String node, int cooldown, long start) {
    }

    public void refresh(ServerPlayer player, List<AbilityState.Entry> entries) {
        boolean natural = entries.stream().anyMatch(entry -> entry.ability() instanceof NaturalWingsAbility);
        FlightPayload.Climb climb = null;
        for (AbilityState.Entry entry : entries) {
            if (entry.ability() instanceof WingsAbility wings && (natural || wings.mode() == WingsAbility.Mode.LEGACY)) {
                climb = new FlightPayload.Climb(entry.path(), wings);
                break;
            }
        }
        effective = new FlightPayload(natural, Optional.ofNullable(climb));
        if (!effective.equals(sent)) {
            Services.PLATFORM.sendToPlayer(player, effective);
            sent = effective;
        }
    }

    public void syncOnRefresh() {
        sent = null;
    }

    public boolean naturalWings() {
        return effective.natural();
    }

    public boolean usesResource(PathType path) {
        return effective.climb().isPresent() && effective.climb().get().path() == path;
    }

    /** Read-only counterpart of the local Dragon Flight motion condition. */
    public boolean thrusting(ServerPlayer player) {
        var climb = effective.climb().orElse(null);
        return climb != null && climb.wings().mode() == WingsAbility.Mode.THRUST && climb.wings().thrust() > 0
                && climb.wings().climbFactor(player, player.getLastClientInput().forward()) > 0
                && CharacterService.get(player).path(climb.path()).resource() > 0;
    }

    void payForClimb(ServerPlayer player) {
        effective.climb().ifPresent(climb -> climb.wings().pay(player, climb.path()));
    }

    public static boolean canFly(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.getAbilities().flying && !player.isPassenger()
                && !player.isInWater() && !player.onClimbable() && !player.hasEffect(MobEffects.LEVITATION);
    }

    public boolean canLaunch(ServerPlayer player) {
        return effective.natural() && launch == null && !player.isFallFlying() && canFly(player)
                && MythboundEvents.allowGlide.test(player);
    }

    public boolean activeLaunch() {
        return launch != null;
    }

    public void launch(ServerPlayer player, PathType path, String node, int cooldown) {
        naturalGlide = false;
        launch = new Launch(path, node, cooldown, player.level().getGameTime());
    }

    public void resetPath(PathType path) {
        if (launch != null && launch.path() == path) {
            launch = null;
        }
    }

    /** A save or clone during flight starts with the full cooldown, never a transferable flight right. */
    public void includeCooldown(Map<String, Integer> saved) {
        if (launch != null && launch.cooldown() > 0) {
            saved.put(CharacterData.cooldownKey(launch.path(), launch.node()), launch.cooldown());
        }
    }

    public boolean canStart(ServerPlayer player) {
        return effective.natural() && canFly(player) || legacyWings() && !player.hasEffect(MobEffects.LEVITATION);
    }

    boolean legacyWings() {
        return effective.climb().isPresent() && effective.climb().get().wings().mode() == WingsAbility.Mode.LEGACY;
    }

    /** Called only at vanilla's successful start, after all eligibility checks. */
    public void started(ServerPlayer player) {
        naturalGlide = effective.natural() && canFly(player);
    }

    public boolean continuing(ServerPlayer player) {
        return naturalGlide && player.isFallFlying() && !player.onGround() && canFly(player);
    }

    public boolean duplicateStart(ServerPlayer player) {
        // A new jump may arrive between the old glide stopping and the next player tick.
        if (naturalGlide && !player.isFallFlying()) {
            naturalGlide = false;
            finishLaunch(player);
        }
        return launch != null && continuing(player);
    }

    public void endSession(ServerPlayer player) {
        naturalGlide = false;
        finishLaunch(player);
        sent = null;
    }

    private void finishLaunch(ServerPlayer player) {
        if (launch != null) {
            Launch ended = launch;
            launch = null;
            CharacterService.setCooldown(player, ended.path(), ended.node(), ended.cooldown());
        }
    }

    public void tick(ServerPlayer player) {
        if (naturalGlide) {
            if (!continuing(player)) {
                naturalGlide = false;
                finishLaunch(player);
            }
        } else if (launch != null) {
            if (!effective.natural() || !canFly(player) || player.isFallFlying()) {
                finishLaunch(player);
            } else if (player.level().getGameTime() - launch.start() >= AbilityRuntime.GLIDE_START) {
                if (player.onGround() || !player.tryToStartFallFlying() || !naturalGlide) {
                    finishLaunch(player);
                }
            }
        }
    }
}
