package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.character.AppearanceSync;
import io.github.emberbocor.mythbound.core.MythboundCore;
import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.command.MythboundCommand;
import io.github.emberbocor.mythbound.core.data.DefinitionLoader;
import io.github.emberbocor.mythbound.core.item.MythboundItems;
import io.github.emberbocor.mythbound.platform.ForgeCharacter;
import io.github.emberbocor.mythbound.platform.ForgeNetwork;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.brewing.PotionBrewEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.ShieldBlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.RegisterEvent;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.registry.MythboundBlocks;
import io.github.emberbocor.mythbound.core.registry.MythboundEffects;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraftforge.common.util.Result;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.CriticalHitEvent;
import net.minecraftforge.eventbus.api.listener.Priority;

@Mod(Mythbound.MODID)
public final class MythboundForge {
    public MythboundForge(FMLJavaModLoadingContext context) {
        MythboundCore.init();
        RegisterEvent.getBus(context.getModBusGroup()).addListener(MythboundForge::register);
        BuildCreativeModeTabContentsEvent.BUS.addListener(MythboundForge::buildCreativeContents);
        ForgeNetwork.register();
        AttachCapabilitiesEvent.Entities.BUS.addListener(event -> {
            if (event.getObject() instanceof Player) {
                event.addCapability(ForgeCharacter.ID, new ForgeCharacter.Provider());
            }
        });
        PlayerEvent.Clone.BUS.addListener(event -> {
            event.getOriginal().reviveCaps();
            ForgeCharacter.get(event.getEntity()).copyFrom(ForgeCharacter.get(event.getOriginal()));
            event.getOriginal().invalidateCaps();
        });
        ServerAboutToStartEvent.BUS.addListener(event -> MythboundEvents.serverStarting(event.getServer()));
        ServerStoppedEvent.BUS.addListener(event -> MythboundEvents.serverStopped());
        AddReloadListenerEvent.BUS.addListener(event -> {
            var registries = event.getRegistries();
            event.addListener(new DefinitionLoader(state -> registries));
        });
        RegisterCommandsEvent.BUS.addListener(event -> MythboundCommand.register(event.getDispatcher()));
        PlayerEvent.StartTracking.BUS.addListener(event ->
                AppearanceSync.start(event.getTarget(), event.getEntity()));
        PlayerEvent.StopTracking.BUS.addListener(event ->
                AppearanceSync.stop(event.getTarget(), event.getEntity()));
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerJoined(player);
            }
        });
        PlayerEvent.PlayerRespawnEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerRespawned(player);
            }
        });
        PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerChangedDimension(player);
            }
        });
        TickEvent.PlayerTickEvent.Post.BUS.addListener(event -> {
            if (event.player() instanceof ServerPlayer player) {
                MythboundEvents.playerTick(player);
            }
        });
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerLeft(player);
            }
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> MythboundEvents.serverTick(event.server()));
        LivingAttackEvent.BUS.addListener(event -> !event.getEntity().level().isClientSide()
                && !MythboundEvents.allowDamage(event.getEntity(), event.getSource()));
        LivingHurtEvent.BUS.addListener(event -> {
            if (!event.getEntity().level().isClientSide()) {
                event.setAmount(MythboundEvents.modifyDamage(event.getEntity(), event.getSource(), event.getAmount()));
            }
            return false;
        });
        ShieldBlockEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (!event.getEntity().level().isClientSide()) {
                MythboundEvents.shieldBlocked(event.getEntity(), event.getDamageSource());
            }
        });
        LivingDeathEvent.BUS.addListener(event -> !event.getEntity().level().isClientSide()
                && !MythboundEvents.allowDeath(event.getEntity(), event.getSource()));
        MobEffectEvent.Applicable.BUS.addListener(event -> {
            if (!event.getEntity().level().isClientSide() && !MythboundEvents.canBeAffected(event.getEntity(), event.getEffectInstance())) {
                event.setResult(Result.DENY);
            }
        });
        LivingChangeTargetEvent.BUS.addListener(event -> !event.getEntity().level().isClientSide()
                && !MythboundEvents.allowTarget(event.getEntity(), event.getNewTarget()));
        EntityJoinLevelEvent.BUS.addListener(event -> {
            if (event.getLevel().isClientSide()) {
                return false;
            }
            if (!MythboundEvents.keepLoadedEntity(event.getEntity())) {
                return true;
            }
            MythboundEvents.entityJoined(event.getEntity());
            return false;
        });
        LivingEvent.LivingVisibilityEvent.BUS.addListener(event ->
                event.modifyVisibility(MythboundEvents.visibility(event.getEntity(), event.getLookingEntity(), 1.0)));
        VanillaGameEvent.BUS.addListener(event -> event.getVanillaEvent() == GameEvent.STEP.value()
                && !MythboundEvents.allowStepVibration(event.getCause()));
        BlockEvent.FarmlandTrampleEvent.BUS.addListener(event -> !MythboundEvents.allowTrample(event.getEntity()));
        CriticalHitEvent.BUS.addListener(event -> {
            boolean vanilla = event.isVanillaCritical() && event.getResult() != Result.DENY || event.getResult() == Result.ALLOW;
            AbilityRuntime.Critical critical = MythboundEvents.critical(event.getEntity(), event.getTarget(), vanilla,
                    vanilla ? event.getDamageModifier() : 1.5F);
            event.setResult(critical.critical() ? Result.ALLOW : Result.DENY);
            event.setDamageModifier(critical.multiplier());
        });
        PlayerInteractEvent.RightClickBlock.BUS.addListener(Priority.LOWEST, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.interactBlock(player, event.getHand(), event.getHitVec());
            }
        });
        LivingEntityUseItemEvent.Tick.BUS.addListener(event -> {
            event.setDuration(MythboundEvents.useItemTick(event.getEntity(), event.getItem(), event.getDuration()));
            return false;
        });
        BabyEntitySpawnEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (event.getCausedByPlayer() instanceof ServerPlayer player) {
                MythboundEvents.bred(player, event.getParentA());
            }
        });
        PotionBrewEvent.Post.BUS.addListener(event -> MythboundEvents.brewed(event::getItem, event.getLength()));
        LivingDamageEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (!event.getEntity().level().isClientSide()) {
                MythboundEvents.damaged(event.getEntity(), event.getSource(), event.getAmount());
            }
        });
        LivingDeathEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (!event.getEntity().level().isClientSide()) {
                MythboundEvents.entityDied(event.getEntity(), event.getSource());
            }
        });
        BlockEvent.BreakEvent.BUS.addListener(Priority.LOWEST, event -> {
            if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()
                    && event.getState().canHarvestBlock(event.getLevel(), event.getPos(), player)) {
                MythboundEvents.blockBroken(player, event.getState());
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            MythboundForgeClient.register();
        }
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.MOB_EFFECT, helper -> MythboundEffects.register(helper::register));
        event.register(Registries.BLOCK, helper -> MythboundBlocks.register(helper::register));
        event.register(Registries.ITEM, helper -> MythboundItems.register(helper::register));
    }

    private static void buildCreativeContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            MythboundItems.ALL.forEach(id -> event.accept(() -> BuiltInRegistries.ITEM.getValue(id)));
        }
    }
}
