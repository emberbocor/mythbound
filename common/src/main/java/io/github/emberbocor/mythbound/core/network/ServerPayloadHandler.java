package io.github.emberbocor.mythbound.core.network;

import java.util.Optional;

import io.github.emberbocor.mythbound.core.EquipmentRecovery;

import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterData;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.character.EvolutionConsent;
import io.github.emberbocor.mythbound.core.config.ServerConfig;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.item.ScrollItem;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Handles client payloads on the server thread; every request is validated again here. */
public final class ServerPayloadHandler {
    public static void handle(ServerPlayer player, CreativeArmorRequest request) {
        CharacterService.get(player).creative.handle(player, request);
    }

    public static void handle(ServerPlayer player, RecoveryReply reply) {
        EquipmentRecovery.reply(player, reply);
    }

    public static void handle(ServerPlayer player, EvolutionConsentRequest request) {
        EvolutionConsent.handle(player, request);
    }

    private ServerPayloadHandler() {
    }

    public static void handle(ServerPlayer player, CreateCharacterPayload payload) {
        CharacterService.create(player, payload.origin(), payload.clazz());
    }

    public static void handle(ServerPlayer player, UnlockNodePayload payload) {
        CharacterService.unlockNode(player, payload.path(), payload.node());
    }

    public static void handle(ServerPlayer player, SetSlotPayload payload) {
        CharacterService.setSlot(player, payload.path(), payload.slot(), payload.node());
    }

    public static void handle(ServerPlayer player, UseSkillPayload payload) {
        CharacterService.useSkill(player, payload.path(), payload.slot());
    }

    public static void handle(ServerPlayer player, ChangeChoicePayload payload) {
        CharacterData data = CharacterService.get(player);
        if (!data.created()) {
            return;
        }
        ScreenKind kind = payload.kind();
        if (kind == ScreenKind.RESPEC) {
            PathType path = payload.value().equals("origin") ? PathType.ORIGIN : payload.value().equals("class") ? PathType.CLASS : null;
            if (path != null && useScroll(player, kind)) {
                CharacterService.respec(player, path);
            }
            return;
        }
        if (kind != ScreenKind.CHANGE_ORIGIN && kind != ScreenKind.CHANGE_CLASS) {
            return;
        }
        PathType path = kind == ScreenKind.CHANGE_ORIGIN ? PathType.ORIGIN : PathType.CLASS;
        Identifier id = Identifier.tryParse(payload.value());
        if (id == null || !Definitions.server().paths(path).containsKey(id)) {
            return;
        }
        boolean replacingMissing = data.path(path).id().isPresent() && CharacterService.definition(data, path) == null;
        if (replacingMissing || useScroll(player, kind)) {
            CharacterService.changePath(player, path, id, !replacingMissing && ServerConfig.get().starterKitOnChange);
        }
    }

    /** Consumes one matching scroll (not in creative); tells the player when it is disabled or missing. */
    private static boolean useScroll(ServerPlayer player, ScreenKind kind) {
        if (!ScrollItem.enabled(kind)) {
            player.sendSystemMessage(Component.translatable("mythbound.message.item_disabled"), true);
            return false;
        }
        Optional<ItemStack> scroll = Optional.empty();
        for (int i = 0; i < player.getInventory().getContainerSize() && scroll.isEmpty(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof ScrollItem item && item.kind() == kind) {
                scroll = Optional.of(stack);
            }
        }
        if (scroll.isEmpty()) {
            player.sendSystemMessage(Component.translatable("mythbound.message.item_missing"), true);
            return false;
        }
        if (!player.hasInfiniteMaterials()) {
            scroll.get().shrink(1);
        }
        return true;
    }
}
