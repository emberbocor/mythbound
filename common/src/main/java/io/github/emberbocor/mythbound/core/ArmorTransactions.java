package io.github.emberbocor.mythbound.core;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.level.GameType;

/** Inventory clicks are predicted locally. Only the server reports a rejected action. */
public final class ArmorTransactions {
    public static volatile Predicate<Player> clientNaturalWings = player -> false;
    public static volatile Predicate<ItemStack> canUseBundle = stack -> true;

    private ArmorTransactions() {
    }

    public static boolean handles(AbstractContainerMenu menu, Player player) {
        if (menu != player.inventoryMenu || menu != player.containerMenu || player.hasInfiniteMaterials()) {
            return false;
        }
        GameType mode = player.gameMode();
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    private static boolean blocked(Player player, EquipmentSlot slot, ItemStack stack) {
        boolean natural = player instanceof ServerPlayer server
                ? AbilityRuntime.state(server).flight.naturalWings() : clientNaturalWings.test(player);
        return NaturalWingsEquipment.blocks(natural, slot, stack);
    }

    public static boolean armorIndex(int index) {
        return index >= InventoryMenu.ARMOR_SLOT_START && index < InventoryMenu.ARMOR_SLOT_END;
    }

    private static boolean blockedSlot(Player player, Slot slot, ItemStack stack) {
        if (!armorIndex(slot.index) || slot.container != player.getInventory() || stack.isEmpty()) {
            return false;
        }
        EquipmentSlot equipment = Inventory.EQUIPMENT_SLOT_MAPPING.get(slot.getContainerSlot());
        return equipment != null && NaturalWingsEquipment.isArmor(equipment)
                && player.inventoryMenu.getSlot(InventoryMenu.ARMOR_SLOT_END - 1 - equipment.getIndex()) == slot
                && blocked(player, equipment, stack) && slot.mayPlace(stack);
    }

    private static void notifyPlayer(Player player, ItemStack stack) {
        if (player instanceof ServerPlayer server) {
            server.sendSystemMessage(Component.translatable(stack.is(Items.ELYTRA)
                    ? "mythbound.message.natural_wings_elytra" : "mythbound.message.natural_wings_item"), true);
        }
    }

    public static boolean rejectPlacement(Player player, Slot slot, ItemStack stack) {
        if (!blockedSlot(player, slot, stack)) {
            return false;
        }
        notifyPlayer(player, stack);
        return true;
    }

    public static boolean stopSwap(Player player, Slot slot, ItemStack source) {
        if (source.isEmpty() || slot.hasItem() && !slot.mayPickup(player)) {
            return false;
        }
        if (rejectPlacement(player, slot, source)) {
            return true;
        }
        // Overflow can call drop and swing locally before a server refusal arrives.
        return player.level().isClientSide() && slot.hasItem() && source.getCount() > slot.getMaxStackSize(source)
                && slot.mayPlace(source);
    }

    public static boolean rejectPickup(Player player, Slot slot, ItemStack carried) {
        if (carried.isEmpty()) {
            return false;
        }
        if (slot.hasItem()) {
            ItemStack worn = slot.getItem();
            if (!slot.mayPickup(player) || (ItemStack.isSameItemSameComponents(worn, carried)
                    ? worn.getCount() >= slot.getMaxStackSize(carried) : carried.getCount() > slot.getMaxStackSize(carried))) {
                return false;
            }
        }
        return rejectPlacement(player, slot, carried);
    }

    /** BundleItem inserts its selected contents before the normal pickup branch. Inspect a detached copy. */
    public static boolean stopBundle(Player player, Slot slot, ItemStack carried) {
        if (slot.hasItem() || !(carried.getItem() instanceof BundleItem) || !canUseBundle.test(carried)
                || !carried.isItemEnabled(player.level().enabledFeatures())) {
            return false;
        }
        BundleContents contents = carried.get(DataComponents.BUNDLE_CONTENTS);
        if (contents == null || contents.isEmpty()) {
            return false;
        }
        ItemStack selected = new BundleContents.Mutable(contents).removeOne();
        // Bundle removal plays an immediate local sound. Defer it even when the client expects success.
        return selected != null && (rejectPlacement(player, slot, selected)
                || player.level().isClientSide() && slot.mayPlace(selected));
    }

    /** Vanilla sends the bundle sound to everyone except the actor who normally predicts it. */
    public static void bundleSound(ServerPlayer player) {
        player.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BUNDLE_REMOVE_ONE),
                player.getSoundSource(), player.getX(), player.getY(), player.getZ(), 0.8F,
                0.8F + player.getRandom().nextFloat() * 0.4F, player.getRandom().nextLong()));
    }

    /** Keep vanilla's start/add phase intact. Only the end packet commits the distribution. */
    public static void filterDrag(Player player, Set<Slot> slots, ItemStack carried) {
        if (carried.isEmpty() || slots.isEmpty()) {
            return;
        }
        if (slots.removeIf(slot -> blockedSlot(player, slot, carried)
                && AbstractContainerMenu.canItemQuickReplace(slot, carried, true)
                && slot.getItem().getCount() < slot.getMaxStackSize(carried))) {
            notifyPlayer(player, carried);
            // A single remaining slot becomes PICKUP. Never turn a stale drag into a swap.
            if (carried.getCount() < slots.size() || slots.stream().anyMatch(slot ->
                    !AbstractContainerMenu.canItemQuickReplace(slot, carried, true)
                    || !slot.mayPlace(carried) || !player.inventoryMenu.canDragTo(slot))) {
                slots.clear();
            }
        }
    }

    public static boolean rejectDispenser(ServerPlayer target, EquipmentSlot slot, ItemStack stack) {
        if (!blocked(target, slot, stack)) {
            return false;
        }
        notifyPlayer(target, stack);
        return true;
    }
}
