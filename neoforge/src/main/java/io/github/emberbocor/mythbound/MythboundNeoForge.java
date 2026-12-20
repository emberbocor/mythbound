package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.network.SetAppearancePayload;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import io.github.emberbocor.mythbound.core.character.AppearanceSync;
import java.util.function.Supplier;

import io.github.emberbocor.mythbound.core.ArmorTransactions;
import io.github.emberbocor.mythbound.core.MythboundCore;
import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.command.MythboundCommand;
import io.github.emberbocor.mythbound.core.data.DefinitionLoader;
import io.github.emberbocor.mythbound.core.item.MythboundItems;
import io.github.emberbocor.mythbound.core.network.ChangeChoicePayload;
import io.github.emberbocor.mythbound.core.network.CharacterPayload;
import io.github.emberbocor.mythbound.core.network.CreateCharacterPayload;
import io.github.emberbocor.mythbound.core.network.DefinitionsPayload;
import io.github.emberbocor.mythbound.core.network.EvolutionPayload;
import io.github.emberbocor.mythbound.core.network.OpenScreenPayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentResult;
import io.github.emberbocor.mythbound.core.network.FlightPayload;
import io.github.emberbocor.mythbound.core.network.ResourcesPayload;
import io.github.emberbocor.mythbound.core.network.ServerPayloadHandler;
import io.github.emberbocor.mythbound.core.network.SetSlotPayload;
import io.github.emberbocor.mythbound.core.network.UnlockNodePayload;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest;
import io.github.emberbocor.mythbound.core.network.RecoveryReply;
import io.github.emberbocor.mythbound.core.network.EvolutionConsentRequest;
import io.github.emberbocor.mythbound.core.network.UseSkillPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.brewing.PotionBrewEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.registry.MythboundBlocks;
import io.github.emberbocor.mythbound.core.registry.MythboundEffects;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@Mod(Mythbound.MODID)
public final class MythboundNeoForge {
    private static final String PROTOCOL_VERSION = "1";
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Mythbound.MODID);
    public static final Supplier<AttachmentType<CharacterData>> CHARACTER = ATTACHMENTS.register("character",
            () -> AttachmentType.builder(CharacterData::new).serialize(CharacterData.STORAGE_CODEC.fieldOf("character")).copyOnDeath().build());

    public MythboundNeoForge(IEventBus modEventBus) {
        MythboundCore.init();
        // NeoForge skips the bundle click override for stacks of more than one bundle.
        ArmorTransactions.canUseBundle = stack -> stack.getCount() == 1;
        ATTACHMENTS.register(modEventBus);
        modEventBus.addListener(MythboundNeoForge::register);
        modEventBus.addListener(MythboundNeoForge::buildCreativeContents);
        modEventBus.addListener(MythboundNeoForge::registerPayloads);
        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener((ServerAboutToStartEvent event) -> MythboundEvents.serverStarting(event.getServer()));
        bus.addListener((ServerStoppedEvent event) -> MythboundEvents.serverStopped());
        bus.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(DefinitionLoader.ID, new NeoForgeDefinitionLoader()));
        bus.addListener((RegisterCommandsEvent event) -> MythboundCommand.register(event.getDispatcher()));
        bus.addListener((PlayerEvent.StartTracking event) ->
                AppearanceSync.start(event.getTarget(), event.getEntity()));
        bus.addListener((PlayerEvent.StopTracking event) ->
                AppearanceSync.stop(event.getTarget(), event.getEntity()));
        bus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerJoined(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerRespawned(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerChangedDimension(player);
            }
        });
        bus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerTick(player);
            }
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.playerLeft(player);
            }
        });
        bus.addListener((ServerTickEvent.Post event) -> MythboundEvents.serverTick(event.getServer()));
        bus.addListener((LivingIncomingDamageEvent event) -> {
            if (event.getEntity().level().isClientSide()) {
                return;
            }
            if (!MythboundEvents.allowDamage(event.getEntity(), event.getSource())) {
                event.setCanceled(true);
            } else {
                event.setAmount(MythboundEvents.modifyDamage(event.getEntity(), event.getSource(), event.getAmount()));
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingShieldBlockEvent event) -> {
            if (event.getBlocked() && !event.getEntity().level().isClientSide()) {
                MythboundEvents.shieldBlocked(event.getEntity(), event.getDamageSource());
            }
        });
        bus.addListener(EventPriority.HIGHEST, (LivingDeathEvent event) -> {
            if (!event.getEntity().level().isClientSide() && !MythboundEvents.allowDeath(event.getEntity(), event.getSource())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((MobEffectEvent.Applicable event) -> {
            if (!event.getEntity().level().isClientSide() && !MythboundEvents.canBeAffected(event.getEntity(), event.getEffectInstance())) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        });
        bus.addListener((LivingChangeTargetEvent event) -> {
            if (!event.getEntity().level().isClientSide() && !MythboundEvents.allowTarget(event.getEntity(), event.getNewAboutToBeSetTarget())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((EnderManAngerEvent event) -> {
            if (!MythboundEvents.allowEndermanStare(event.getPlayer())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((EntityJoinLevelEvent event) -> {
            if (!event.getLevel().isClientSide()) {
                if (!MythboundEvents.keepLoadedEntity(event.getEntity())) {
                    event.setCanceled(true);
                } else {
                    MythboundEvents.entityJoined(event.getEntity());
                }
            }
        });
        bus.addListener((LivingEvent.LivingVisibilityEvent event) ->
                event.modifyVisibility(MythboundEvents.visibility(event.getEntity(), event.getLookingEntity(), 1.0)));
        bus.addListener((VanillaGameEvent event) -> {
            if (event.getVanillaEvent().is(GameEvent.STEP.key()) && !MythboundEvents.allowStepVibration(event.getCause())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((BlockEvent.FarmlandTrampleEvent event) -> {
            if (!MythboundEvents.allowTrample(event.getEntity())) {
                event.setCanceled(true);
            }
        });
        bus.addListener((CriticalHitEvent event) -> {
            AbilityRuntime.Critical critical = MythboundEvents.critical(event.getEntity(), event.getTarget(), event.isCriticalHit(),
                    event.isCriticalHit() ? event.getDamageMultiplier() : 1.5F);
            event.setCriticalHit(critical.critical());
            event.setDamageMultiplier(critical.multiplier());
        });
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                MythboundEvents.interactBlock(player, event.getHand(), event.getHitVec());
            }
        });
        bus.addListener((LivingEntityUseItemEvent.Tick event) ->
                event.setDuration(MythboundEvents.useItemTick(event.getEntity(), event.getItem(), event.getDuration())));
        bus.addListener(EventPriority.LOWEST, (BabyEntitySpawnEvent event) -> {
            if (!event.isCanceled() && event.getCausedByPlayer() instanceof ServerPlayer player) {
                MythboundEvents.bred(player, event.getParentA());
            }
        });
        bus.addListener((PotionBrewEvent.Post event) -> MythboundEvents.brewed(event::getItem, event.getLength()));
        bus.addListener(EventPriority.LOWEST, (LivingDamageEvent.Pre event) -> {
            if (!event.getEntity().level().isClientSide()) {
                MythboundEvents.damaged(event.getEntity(), event.getSource(), event.getNewDamage());
            }
        });
        bus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> {
            if (!event.isCanceled() && !event.getEntity().level().isClientSide()) {
                MythboundEvents.entityDied(event.getEntity(), event.getSource());
            }
        });
        bus.addListener(EventPriority.LOWEST, (BlockDropsEvent event) -> {
            if (event.getBreaker() instanceof ServerPlayer player) {
                MythboundEvents.blockBroken(player, event.getState());
            }
        });
    }

    private static void register(RegisterEvent event) {
        event.register(Registries.MOB_EFFECT, helper -> MythboundEffects.register(helper::register));
        event.register(Registries.BLOCK, helper -> MythboundBlocks.register(helper::register));
        event.register(Registries.ITEM, helper -> MythboundItems.register(helper::register));
    }

    private static void buildCreativeContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            MythboundItems.ALL.forEach(id -> event.accept(BuiltInRegistries.ITEM.getValue(id)));
        }
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL_VERSION)
                .playToClient(DefinitionsPayload.TYPE, DefinitionsPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(CharacterPayload.TYPE, CharacterPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(FlightPayload.TYPE, FlightPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(ResourcesPayload.TYPE, ResourcesPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(OpenScreenPayload.TYPE, OpenScreenPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(EvolutionPayload.TYPE, EvolutionPayload.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(CreativeArmorResult.TYPE, CreativeArmorResult.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToClient(RecoveryUpdate.TYPE, RecoveryUpdate.STREAM_CODEC, (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToServer(CreateCharacterPayload.TYPE, CreateCharacterPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(UnlockNodePayload.TYPE, UnlockNodePayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(SetSlotPayload.TYPE, SetSlotPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(UseSkillPayload.TYPE, UseSkillPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(ChangeChoicePayload.TYPE, ChangeChoicePayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(CreativeArmorRequest.TYPE, CreativeArmorRequest.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                })
                .playToServer(RecoveryReply.TYPE, RecoveryReply.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                });

        event.registrar(PROTOCOL_VERSION).optional()
                .playToClient(EvolutionConsentResult.TYPE, EvolutionConsentResult.STREAM_CODEC,
                        (payload, context) -> NeoForgeClientBridge.handle(payload))
                .playToServer(EvolutionConsentRequest.TYPE, EvolutionConsentRequest.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ServerPayloadHandler.handle(player, payload);
                    }
                });

        event.registrar(PROTOCOL_VERSION).optional()
                .playToClient(AppearancePayload.TYPE, AppearancePayload.STREAM_CODEC.cast(),
                        (payload, context) -> NeoForgeClientBridge.appearance(context.connection(), payload))
                .playToServer(SetAppearancePayload.TYPE, SetAppearancePayload.STREAM_CODEC.cast(), (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        AppearanceSync.handle(player, payload);
                    }
                });

        event.registrar(PROTOCOL_VERSION).optional()
                .playToClient(ThrustPayload.TYPE, ThrustPayload.STREAM_CODEC.cast(),
                        (payload, context) -> NeoForgeClientBridge.thrust(context.connection(), payload));
    }
}
