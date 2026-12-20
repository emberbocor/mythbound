package io.github.emberbocor.mythbound;

import io.github.emberbocor.mythbound.core.network.ThrustPayload;
import io.github.emberbocor.mythbound.core.network.SetAppearancePayload;
import io.github.emberbocor.mythbound.core.network.AppearancePayload;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ClientboundPlayChannelEvents;
import io.github.emberbocor.mythbound.core.character.AppearanceSync;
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
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import io.github.emberbocor.mythbound.core.registry.MythboundBlocks;
import io.github.emberbocor.mythbound.core.registry.MythboundEffects;

public final class MythboundFabric implements ModInitializer {
    public static final AttachmentType<CharacterData> CHARACTER = AttachmentRegistry.create(Mythbound.id("character"),
            builder -> builder.persistent(CharacterData.STORAGE_CODEC).copyOnDeath().initializer(CharacterData::new));
    /** Whether the block being broken drops its items, decided before the tool takes damage. */
    private static boolean harvesting;

    @Override
    public void onInitialize() {
        MythboundCore.init();
        MythboundEvents.allowGlide = player -> EntityElytraEvents.ALLOW.invoker().allowElytraFlight(player);
        MythboundEffects.register((id, effect) -> Registry.register(BuiltInRegistries.MOB_EFFECT, id, effect));
        MythboundBlocks.register((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
        MythboundItems.register((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> MythboundItems.ALL.forEach(id -> output.accept(BuiltInRegistries.ITEM.getValue(id))));
        registerPayloads();
        EntityTrackingEvents.START_TRACKING.register(AppearanceSync::start);
        EntityTrackingEvents.STOP_TRACKING.register(AppearanceSync::stop);
        ClientboundPlayChannelEvents.REGISTER.register((listener, sender, server, channels) -> {
            if (channels.contains(AppearancePayload.TYPE.id()) || channels.contains(ThrustPayload.TYPE.id())) {
                server.execute(() -> AppearanceSync.channelsReady(listener.player));
            }
        });
        ServerLifecycleEvents.SERVER_STARTING.register(MythboundEvents::serverStarting);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> MythboundEvents.serverStopped());
        ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(DefinitionLoader.ID,
                new DefinitionLoader(state -> state.get(ResourceLoader.REGISTRY_LOOKUP_KEY)));
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> MythboundCommand.register(dispatcher));
        ServerPlayerEvents.JOIN.register(MythboundEvents::playerJoined);
        // Fabric transfers copy-on-death attachments in the default phase.
        Identifier afterAttachments = Mythbound.id("after_attachments");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, afterAttachments);
        ServerPlayerEvents.AFTER_RESPAWN.register(afterAttachments,
                (oldPlayer, newPlayer, alive) -> MythboundEvents.playerRespawned(newPlayer));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> MythboundEvents.playerChangedDimension(player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> MythboundEvents.playerLeft(handler.player)));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            server.getPlayerList().getPlayers().forEach(MythboundEvents::playerTick);
            MythboundEvents.serverTick(server);
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> MythboundEvents.allowDamage(entity, source));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
            if (blocked) {
                MythboundEvents.shieldBlocked(entity, source);
            }
            MythboundEvents.damaged(entity, source, damage);
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> MythboundEvents.allowDeath(entity, source));
        ServerLivingEntityEvents.AFTER_DEATH.register(MythboundEvents::entityDied);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!MythboundEvents.keepLoadedEntity(entity)) {
                entity.discard();
            } else {
                MythboundEvents.entityJoined(entity);
            }
        });
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (player instanceof ServerPlayer serverPlayer) {
                MythboundEvents.interactBlock(serverPlayer, hand, hit);
            }
            return InteractionResult.PASS;
        });
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> {
            harvesting = !player.isCreative() && player.hasCorrectToolForDrops(state);
            return true;
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (harvesting && player instanceof ServerPlayer serverPlayer) {
                MythboundEvents.blockBroken(serverPlayer, state);
            }
        });
    }

    private static void registerPayloads() {
        PayloadTypeRegistry.clientboundPlay().register(DefinitionsPayload.TYPE, DefinitionsPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CharacterPayload.TYPE, CharacterPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(FlightPayload.TYPE, FlightPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(CreativeArmorResult.TYPE, CreativeArmorResult.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(RecoveryUpdate.TYPE, RecoveryUpdate.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(EvolutionConsentResult.TYPE, EvolutionConsentResult.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(ResourcesPayload.TYPE, ResourcesPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(OpenScreenPayload.TYPE, OpenScreenPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(EvolutionPayload.TYPE, EvolutionPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(CreateCharacterPayload.TYPE, CreateCharacterPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(UnlockNodePayload.TYPE, UnlockNodePayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(SetSlotPayload.TYPE, SetSlotPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(UseSkillPayload.TYPE, UseSkillPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(CreativeArmorRequest.TYPE, CreativeArmorRequest.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(RecoveryReply.TYPE, RecoveryReply.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(EvolutionConsentRequest.TYPE, EvolutionConsentRequest.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(ThrustPayload.TYPE, ThrustPayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.clientboundPlay().register(AppearancePayload.TYPE, AppearancePayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(SetAppearancePayload.TYPE, SetAppearancePayload.STREAM_CODEC.cast());
        PayloadTypeRegistry.serverboundPlay().register(ChangeChoicePayload.TYPE, ChangeChoicePayload.STREAM_CODEC.cast());
        ServerPlayNetworking.registerGlobalReceiver(CreateCharacterPayload.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(UnlockNodePayload.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(SetSlotPayload.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(UseSkillPayload.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(CreativeArmorRequest.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(RecoveryReply.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(EvolutionConsentRequest.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(SetAppearancePayload.TYPE, (payload, context) ->
                AppearanceSync.handle(context.player(), payload));
        ServerPlayNetworking.registerGlobalReceiver(ChangeChoicePayload.TYPE, (payload, context) -> ServerPayloadHandler.handle(context.player(), payload));
    }
}
