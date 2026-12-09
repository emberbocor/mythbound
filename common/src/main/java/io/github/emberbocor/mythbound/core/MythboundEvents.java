package io.github.emberbocor.mythbound.core;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.SummonCredit;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Loader-independent entry points; each loader forwards its events here. */
public final class MythboundEvents {
    @Nullable
    private static volatile MinecraftServer server;

    private MythboundEvents() {
    }

    public static void serverStarting(MinecraftServer startingServer) {
        server = startingServer;
        ServerConfig.load();
    }

    public static void serverStopped() {
        server = null;
    }

    /** After {@code /reload} (and the first load): new definitions go to every player. */
    public static void definitionsReloaded() {
        MinecraftServer current = server;
        if (current != null) {
            current.execute(() -> current.getPlayerList().getPlayers().forEach(CharacterService::onDefinitionsReloaded));
        }
    }

    public static void playerJoined(ServerPlayer player) {
        CharacterService.onJoin(player);
    }

    public static void playerRespawned(ServerPlayer player) {
        CharacterService.onRespawn(player);
    }

    public static void playerChangedDimension(ServerPlayer player) {
        CharacterService.onRespawn(player);
    }

    public static void playerTick(ServerPlayer player) {
        CharacterService.tick(player);
    }

    /** {@code false} cancels the damage (character not created yet). */
    public static boolean allowDamage(LivingEntity entity) {
        return !(entity instanceof ServerPlayer player) || CharacterService.allowDamage(player);
    }

    /** Damage that was dealt (after armor), for resource bars and combat state. */
    public static void damaged(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0) {
            return;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            CharacterService.onDealDamage(attacker, victim, amount);
        }
        if (victim instanceof ServerPlayer player) {
            CharacterService.onTakeDamage(player, source.getEntity(), amount);
        }
    }

    public static void entityDied(LivingEntity victim, DamageSource source) {
        Entity killer = source.getEntity();
        if (killer instanceof ServerPlayer player) {
            if (player != victim) {
                CharacterService.onKill(player, victim);
            }
        } else if (killer != null && killer.level().getServer() != null) {
            SummonCredit.Binding binding = SummonCredit.binding(killer);
            ServerPlayer owner = binding == null ? null : killer.level().getServer().getPlayerList().getPlayer(binding.owner());
            if (owner != null && owner != victim) {
                CharacterService.onSummonKill(owner, victim, binding.multiplier());
            }
        }
        if (victim instanceof ServerPlayer player) {
            CharacterService.onDeath(player);
        }
    }

    /** A block {@code player} mined that drops its items: not in creative, and with a tool that can harvest it. */
    public static void blockBroken(ServerPlayer player, BlockState state) {
        CharacterService.onBlockBroken(player, state);
    }
}
