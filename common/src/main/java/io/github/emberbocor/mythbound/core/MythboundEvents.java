package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.ability.runtime.MobControl;
import io.github.emberbocor.mythbound.core.ability.runtime.Reveals;
import io.github.emberbocor.mythbound.core.ability.runtime.Summons;
import io.github.emberbocor.mythbound.core.ability.runtime.Zones;
import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.xp.BrewCredit;
import io.github.emberbocor.mythbound.core.xp.PlantedTrees;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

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
        CharacterService.onChangedDimension(player);
    }

    public static void playerLeft(ServerPlayer player) {
        CharacterService.onLeave(player);
    }

    public static void playerTick(ServerPlayer player) {
        CharacterService.tick(player);
    }

    /** At the end of every server tick, after all entity updates. */
    public static void serverTick(MinecraftServer current) {
        MobControl.tick();
        Summons.tick(current);
        Zones.tick(current);
        PlantedTrees.tick(current);
        Reveals.tick(current);
    }

    /** {@code false} cancels the damage: character not created yet, or the attacker is stunned. */
    public static boolean allowDamage(LivingEntity entity, DamageSource source) {
        return (!(entity instanceof ServerPlayer player) || CharacterService.allowDamage(player)) && !MobControl.isStunned(source.getEntity());
    }

    /** The damage {@code victim} takes after ability modifiers; called before armor on every loader. */
    public static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        return AbilityRuntime.modifyDamage(victim, source, amount);
    }

    /** {@code false} cancels the death: summons are removed instead, so they drop nothing. */
    public static boolean allowDeath(LivingEntity entity) {
        return Summons.allowDeath(entity);
    }

    /** {@code false} for leftover summons and zone markers loaded again after a restart: they are removed. */
    public static boolean keepLoadedEntity(Entity entity) {
        return !(entity.entityTags().contains(Summons.TAG) && !Summons.isTracked(entity)
                || entity.entityTags().contains(Zones.TAG) && !Zones.isTracked(entity));
    }

    /** Damage that was dealt (after armor), for resource bars, combat state and triggers. */
    public static void damaged(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0) {
            return;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            CharacterService.onDealDamage(attacker, victim, source, amount);
        }
        if (victim instanceof ServerPlayer player) {
            CharacterService.onTakeDamage(player, source.getEntity(), source, amount);
        }
    }

    public static void shieldBlocked(LivingEntity blocker, DamageSource source) {
        if (blocker instanceof ServerPlayer player) {
            CharacterService.onShieldBlock(player, source);
        }
    }

    public static void interactBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        CharacterService.onInteractBlock(player, hand, hit);
    }

    /** Two animals bred because of {@code player}. */
    public static void bred(ServerPlayer player, Entity parent) {
        CharacterService.onActivity(player, new Activity(Activity.Kind.BREED, parent, ItemStack.EMPTY, null, 1));
    }

    /** A brewing cycle finished in {@code stand}. */
    public static void brewed(@Nullable BlockEntity stand) {
        BrewCredit.finished(stand);
    }

    /** A brewing cycle finished in the stand holding these stacks (loaders whose event has no position). */
    public static void brewed(IntFunction<ItemStack> slots, int size) {
        BrewCredit.finished(slots, size);
    }

    /** Draw time of bows and crossbows for the client's own player; set by the client. */
    public static volatile ToDoubleFunction<Player> clientDrawTime = player -> 1.0;
    private static final Map<LivingEntity, float[]> DRAW_PROGRESS = new WeakHashMap<>();

    /**
     * Called every tick while an entity uses an item, on both sides, with the remaining use ticks; returns the new
     * value. Holding the count back (or skipping ticks) makes bows and crossbows draw slower (or faster).
     */
    public static int useItemTick(LivingEntity entity, ItemStack stack, int remaining) {
        if (!(entity instanceof Player player) || !(stack.getItem() instanceof BowItem || stack.getItem() instanceof CrossbowItem)) {
            return remaining;
        }
        double multiplier = player instanceof ServerPlayer serverPlayer ? CharacterService.drawTimeMultiplier(serverPlayer) : clientDrawTime.applyAsDouble(player);
        synchronized (DRAW_PROGRESS) {
            float[] progress = DRAW_PROGRESS.computeIfAbsent(entity, key -> new float[1]);
            if (remaining >= stack.getUseDuration(entity)) {
                progress[0] = 0;
            }
            if (multiplier > 1) {
                progress[0] += (float) (1 - 1 / multiplier);
                if (progress[0] >= 1) {
                    progress[0] -= 1;
                    return remaining + 1;
                }
            } else if (multiplier < 1) {
                progress[0] += (float) (1 / multiplier - 1);
                while (progress[0] >= 1 && remaining > 1) {
                    progress[0] -= 1;
                    remaining--;
                }
            }
        }
        return remaining;
    }

    /** Hunger exhaustion the player gets, after food abilities. */
    public static float exhaustion(Player player, float amount) {
        return player instanceof ServerPlayer serverPlayer && CharacterService.get(serverPlayer).created()
                ? (float) (amount * AbilityRuntime.exhaustionMultiplier(serverPlayer)) : amount;
    }

    public static void entityDied(LivingEntity victim, DamageSource source) {
        Entity killer = source.getEntity();
        if (killer instanceof ServerPlayer player) {
            if (player != victim) {
                CharacterService.onKill(player, victim, source);
            }
        } else if (killer != null && killer.level().getServer() != null) {
            SummonCredit.Binding binding = SummonCredit.binding(killer);
            ServerPlayer owner = binding == null ? null : killer.level().getServer().getPlayerList().getPlayer(binding.owner());
            if (owner != null && owner != victim) {
                CharacterService.onSummonKill(owner, victim, source, binding.multiplier());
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
