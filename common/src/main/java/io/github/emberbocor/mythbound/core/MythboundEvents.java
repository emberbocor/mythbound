package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.core.character.AppearanceSync;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.ability.runtime.MobControl;
import io.github.emberbocor.mythbound.core.ability.runtime.Reveals;
import io.github.emberbocor.mythbound.core.ability.runtime.Beams;
import io.github.emberbocor.mythbound.core.ability.runtime.Concealment;
import io.github.emberbocor.mythbound.core.ability.runtime.Crafting;
import io.github.emberbocor.mythbound.core.ability.runtime.Delays;
import io.github.emberbocor.mythbound.core.ability.runtime.Displays;
import io.github.emberbocor.mythbound.core.ability.runtime.FreshSpawn;
import io.github.emberbocor.mythbound.core.ability.runtime.Lines;
import io.github.emberbocor.mythbound.core.ability.runtime.Marks;
import io.github.emberbocor.mythbound.core.ability.runtime.Missiles;
import io.github.emberbocor.mythbound.core.ability.runtime.MobRelations;
import io.github.emberbocor.mythbound.core.ability.runtime.Pets;
import io.github.emberbocor.mythbound.core.ability.runtime.Projectiles;
import io.github.emberbocor.mythbound.core.ability.runtime.SpectralWeapons;
import io.github.emberbocor.mythbound.core.ability.runtime.Summons;
import io.github.emberbocor.mythbound.core.ability.runtime.Zones;
import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.xp.BrewCredit;
import io.github.emberbocor.mythbound.core.xp.PlantedTrees;
import java.util.Map;
import java.util.WeakHashMap;
import io.github.emberbocor.mythbound.core.ability.LavaSwimAbility;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import io.github.emberbocor.mythbound.core.api.SummonCredit;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.character.EvolutionConsent;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import io.github.emberbocor.mythbound.core.data.Definitions;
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
        Definitions.publish(startingServer);
        ServerConfig.load();
    }

    public static void serverStopped() {
        server = null;
        AppearanceSync.clear();
        EvolutionConsent.stop();
        Definitions.stop();
    }

    public static void definitionsReloaded(MinecraftServer current) {
        if (server == current && Definitions.publish(current)) {
            current.getPlayerList().getPlayers().forEach(CharacterService::onDefinitionsReloaded);
        }
    }

    public static void playerJoined(ServerPlayer player) {
        CharacterService.onJoin(player);
        AppearanceSync.ready(player);
    }

    public static void playerRespawned(ServerPlayer player) {
        EvolutionConsent.leave(player);
        EquipmentRecovery.remove(player);
        CharacterService.get(player).creative.invalidate(player);
        CharacterService.onRespawn(player);
        AppearanceSync.ready(player);
    }

    public static void playerChangedDimension(ServerPlayer player) {
        EvolutionConsent.leave(player);
        EquipmentRecovery.remove(player);
        CharacterService.get(player).creative.invalidate(player);
        CharacterService.onChangedDimension(player);
        AppearanceSync.ready(player);
    }

    public static void playerLeft(ServerPlayer player) {
        EvolutionConsent.leave(player);
        EquipmentRecovery.remove(player);
        CharacterService.get(player).creative.leave(player);
        AppearanceSync.leave(player);
        CharacterService.onLeave(player);
    }

    public static void playerTick(ServerPlayer player) {
        CharacterService.get(player).creative.tick(player);
        CharacterService.tick(player);
        AppearanceSync.updateThrust(player);
        EvolutionConsent.tick(player);
    }

    /** At the end of every server tick, after all entity updates. */
    public static void serverTick(MinecraftServer current) {
        MobControl.tick();
        Summons.tick(current);
        Zones.tick(current);
        Lines.tick(current);
        Beams.tick(current);
        Delays.tick(current);
        Projectiles.tick(current);
        Missiles.tick(current);
        SpectralWeapons.tick(current);
        Concealment.tick(current);
        Displays.tick();
        if (current.getTickCount() % 20 == 0) {
            Marks.tick();
            Pets.tick();
        }
        PlantedTrees.tick(current);
        Reveals.tick(current);
        current.getPlayerList().getPlayers().forEach(EquipmentRecovery::tick);
    }

    /** {@code false} cancels the damage: character not created yet, or the attacker is stunned. */
    public static boolean allowDamage(LivingEntity entity, DamageSource source) {
        return (!(entity instanceof ServerPlayer player) || CharacterService.allowDamage(player)) && !MobControl.isStunned(source.getEntity());
    }

    /** The damage {@code victim} takes after ability modifiers; called before armor on every loader. */
    public static float modifyDamage(LivingEntity victim, DamageSource source, float amount) {
        return AbilityRuntime.modifyDamage(victim, source, amount);
    }

    /**
     * {@code false} cancels the death: summons are removed instead, so they drop nothing, and a death prevention passive
     * keeps a player alive (after a totem in hand, which goes first on every loader).
     */
    public static boolean allowDeath(LivingEntity entity, DamageSource source) {
        return Summons.allowDeath(entity) && !(entity instanceof ServerPlayer player && AbilityRuntime.preventDeath(player, source));
    }

    /** {@code false} for leftover summons and zone markers loaded again after a restart: they are removed. */
    public static boolean keepLoadedEntity(Entity entity) {
        return FreshSpawn.isJoining(entity) || !(entity.entityTags().contains(Summons.TAG) && !Summons.isTracked(entity)
                || entity.entityTags().contains(Zones.TAG) && !Zones.isTracked(entity) && !Displays.isTracked(entity)
                && !Missiles.isTracked(entity) && !SpectralWeapons.isTracked(entity));
    }

    /** An entity was added to a server level (after {@link #keepLoadedEntity} allowed it). */
    public static void entityJoined(Entity entity) {
        Projectiles.joined(entity);
    }

    /** How visible {@code entity} is to {@code looker}, after abilities (multiplies the distance mobs notice it from). */
    public static double visibility(LivingEntity entity, @Nullable Entity looker, double visibility) {
        return entity instanceof ServerPlayer player ? visibility * AbilityRuntime.detectionMultiplier(player, looker) : visibility;
    }

    /** {@code false} when the footstep of {@code entity} must not cause a vibration. */
    public static boolean allowStepVibration(@Nullable Entity entity) {
        return !(entity instanceof ServerPlayer player && AbilityRuntime.any(player, PassiveAbility::silentSteps));
    }

    /** {@code false} when {@code entity} falling on farmland must not trample it. */
    public static boolean allowTrample(Entity entity) {
        return !(entity instanceof ServerPlayer player && AbilityRuntime.any(player, PassiveAbility::noTrample));
    }

    /** Swimming speed of the client's own player; set by the client. */
    public static volatile ToDoubleFunction<Player> clientSwimSpeed = player -> 1.0;

    /** Swimming speed multiplier of {@code entity}, on both sides (loaders without a swim speed attribute). */
    public static double swimSpeed(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            double multiplier = 1;
            for (var entry : AbilityRuntime.state(player).entries) {
                multiplier *= entry.ability().swimSpeedMultiplier();
            }
            return multiplier;
        }
        return entity instanceof Player player && player.level().isClientSide() ? clientSwimSpeed.applyAsDouble(player) : 1.0;
    }

    /** A melee hit: whether it is critical and the damage factor of a critical hit (vanilla 1.5). */
    public static AbilityRuntime.Critical critical(Player player, Entity target, boolean vanilla, float multiplier) {
        if (player instanceof ServerPlayer serverPlayer) {
            AbilityRuntime.Critical critical = AbilityRuntime.critical(serverPlayer, target, vanilla);
            return new AbilityRuntime.Critical(critical.critical(), multiplier / 1.5F * critical.multiplier());
        }
        return new AbilityRuntime.Critical(vanilla, multiplier);
    }

    /** Extra Looting levels of {@code entity}, added to its Looting enchantment level. */
    public static int lootingBonus(LivingEntity entity) {
        return entity instanceof ServerPlayer player && CharacterService.get(player).created() ? AbilityRuntime.lootingBonus(player) : 0;
    }

    @FunctionalInterface
    public interface ClientArmorUse {
        @Nullable InteractionResult defer(Player actor, Player recipient, EquipmentSlot slot, ItemStack stack);
    }

    public static volatile ClientArmorUse clientArmorUse = (actor, recipient, slot, stack) -> null;

    /** Called only after Equippable has accepted the slot, wearer and stack. */
    @Nullable
    public static InteractionResult beforeArmorUse(Player actor, Player recipient, EquipmentSlot slot, ItemStack stack) {
        if (!NaturalWingsEquipment.isArmor(slot) || stack.isEmpty()) {
            return null;
        }
        if (actor.level().isClientSide()) {
            return clientArmorUse.defer(actor, recipient, slot, stack);
        }
        if (recipient instanceof ServerPlayer wearer && actor instanceof ServerPlayer sender
                && NaturalWingsEquipment.blocks(AbilityRuntime.state(wearer).flight.naturalWings(), slot, stack)) {
            String key = actor != recipient ? "mythbound.message.natural_wings_target"
                    : stack.is(Items.ELYTRA) ? "mythbound.message.natural_wings_elytra" : "mythbound.message.natural_wings_item";
            sender.sendSystemMessage(Component.translatable(key), true);
            return InteractionResult.FAIL;
        }
        return null;
    }

    /** Loader veto for checks that bypass vanilla's equipment loop. */
    public static volatile Predicate<Player> allowGlide = player -> true;

    /** Whether the client's own player may start gliding without an elytra. */
    public static volatile Predicate<Player> clientCanGlide = player -> false;

    /** Whether {@code entity} glides with a glide skill or wings (no elytra needed), on both sides. */
    public static boolean canGlide(Player player) {
        return player instanceof ServerPlayer serverPlayer ? AbilityRuntime.canGlide(serverPlayer) : clientCanGlide.test(player);
    }

    /** Lava swimming of the client's own player; set by the client. */
    public static volatile Function<Player, LavaSwimAbility> clientLavaSwim = player -> null;

    /** The lava swim passive of {@code entity}, on both sides; {@code null} for vanilla lava movement. */
    @Nullable
    public static LavaSwimAbility lavaSwim(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            return CharacterService.get(player).created() ? AbilityRuntime.lavaSwim(player) : null;
        }
        return entity instanceof Player player && player.level().isClientSide() ? clientLavaSwim.apply(player) : null;
    }

    /** {@code false} when {@code effect} must not be applied to {@code entity}. */
    public static boolean canBeAffected(LivingEntity entity, MobEffectInstance effect) {
        return !(entity instanceof ServerPlayer player && CharacterService.get(player).created()
                && AbilityRuntime.any(player, ability -> ability.blocksEffect(effect.getEffect())));
    }

    /** Instant Health and Instant Damage are swapped for {@code entity}. */
    public static boolean invertedHealing(LivingEntity entity) {
        return entity instanceof ServerPlayer player && CharacterService.get(player).created() && AbilityRuntime.any(player, PassiveAbility::invertedHealing);
    }

    /** Piglins treat {@code entity} as if it wore gold armor. */
    public static boolean piglinNeutral(LivingEntity entity) {
        return entity instanceof ServerPlayer player && CharacterService.get(player).created() && AbilityRuntime.any(player, PassiveAbility::piglinNeutral);
    }

    /** {@code false} when an enderman must not get angry at {@code player} for being looked at. */
    public static boolean allowEndermanStare(Player player) {
        return !(player instanceof ServerPlayer serverPlayer && CharacterService.get(serverPlayer).created()
                && AbilityRuntime.any(serverPlayer, PassiveAbility::stareImmune));
    }

    /** {@code false} when {@code mob} must not target {@code target} (neutral mobs before the player hits them). */
    public static boolean allowTarget(LivingEntity mob, @Nullable LivingEntity target) {
        return MobRelations.allowTarget(mob, target);
    }

    /** A crafting or smithing result before {@code player} takes it. */
    public static void crafted(Player player, ItemStack result) {
        Crafting.forge(player, result);
    }

    /** The level cost of an anvil result for {@code player}; may also change the result. */
    public static int anvil(Player player, ItemStack input, ItemStack result, int cost) {
        return Crafting.anvil(player, input, result, cost);
    }

    /** Damage that was dealt (after armor), for resource bars, combat state and triggers. */
    public static void damaged(LivingEntity victim, DamageSource source, float amount) {
        if (victim instanceof ServerPlayer player) {
            AbilityRuntime.spareArmor(player);
        }
        if (amount <= 0) {
            return;
        }
        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            MobRelations.hurt(attacker, victim);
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
        SummonCredit.Binding binding = source.getDirectEntity() == null ? null : SummonCredit.binding(source.getDirectEntity());
        if (binding == null && killer != null && !(killer instanceof ServerPlayer)) {
            binding = SummonCredit.binding(killer);
        }
        if (binding != null) {
            ServerPlayer owner = victim.level().getServer() == null ? null : victim.level().getServer().getPlayerList().getPlayer(binding.owner());
            if (owner != null && owner != victim) {
                CharacterService.onSummonKill(owner, victim, source, binding.multiplier(), binding.path());
            }
        } else if (killer instanceof ServerPlayer player && player != victim) {
            CharacterService.onKill(player, victim, source);
        }
        AbilityRuntime.nearbyDeath(victim, source);
        if (victim instanceof ServerPlayer player) {
            CharacterService.onDeath(player);
        }
    }

    /** A block {@code player} mined that drops its items: not in creative, and with a tool that can harvest it. */
    public static void blockBroken(ServerPlayer player, BlockState state) {
        CharacterService.onBlockBroken(player, state);
    }
}
