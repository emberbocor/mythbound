package io.github.emberbocor.mythbound.core;

import java.util.ArrayList;
import java.util.List;

import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest.Action;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/** All simulation operates on copies. Only CreativeArmorSession publishes a completed plan. */
final class CreativeArmorPlan {
    private final ServerPlayer player;
    private final InventoryMenu menu;
    private final CreativeArmorRequest request;
    private final ItemStack[] after = new ItemStack[46];
    private ItemStack cursor;
    private boolean bundleSound;
    private ItemStack denied = ItemStack.EMPTY;

    CreativeArmorPlan(ServerPlayer player, CreativeArmorRequest request) {
        this.player = player;
        this.menu = player.inventoryMenu;
        this.request = request;
        this.cursor = request.cursor().copy();
        for (int i = 5; i <= 45; i++) {
            after[i] = menu.getSlot(i).getItem().copy();
        }
    }

    private boolean valid(int i) {
        Slot slot = menu.getSlot(i);
        int inventory = slot.getContainerSlot();
        if (slot.container != player.getInventory() || slot.index != i || !slot.isActive()) {
            return false;
        }
        if (ArmorTransactions.armorIndex(i)) {
            EquipmentSlot equipment = Inventory.EQUIPMENT_SLOT_MAPPING.get(inventory);
            return equipment != null && NaturalWingsEquipment.isArmor(equipment) && i == 8 - equipment.getIndex();
        }
        return inventory == (i == 45 ? Inventory.SLOT_OFFHAND : i >= 36 ? i - 36 : i);
    }

    boolean simulate() {
        long mask = request.targets();
        if ((mask & ~CreativeArmorResult.PLAYER_SLOTS) != 0 || (mask & 0x1e0L) == 0) {
            return false;
        }
        if (request.action() == Action.DRAG) {
            return drag(mask);
        }
        int i = Long.numberOfTrailingZeros(mask);
        if (Long.bitCount(mask) != 1 || !valid(i) || !menu.getSlot(i).mayPickup(player)) {
            return false;
        }
        int button = request.button();
        return switch (request.action()) {
            case PICKUP -> button >= 0 && button <= 1 && pickup(i, button);
            case SHIFT_ALL -> button == 0 && shiftAll(i, request.source());
            case SWAP -> (button >= 0 && button < 9 || button == Inventory.SLOT_OFFHAND)
                    && transfer(i, button == Inventory.SLOT_OFFHAND ? 45 : 36 + button);
            case SHIFT, TOUCH -> button >= 0 && (button <= 1 || button == 2 && request.action() == Action.TOUCH) && transfer(i, request.source());
            default -> false;
        };
    }

    private boolean allowed(int i, ItemStack stack) {
        if (ArmorTransactions.armorIndex(i) && ArmorTransactions.blocked(player,
                Inventory.EQUIPMENT_SLOT_MAPPING.get(menu.getSlot(i).getContainerSlot()), stack)) {
            denied = stack.copy();
            return false;
        }
        return true;
    }

    private boolean pickup(int i, int button) {
        if (cursor.isEmpty()) {
            return false;
        }
        Slot target = menu.getSlot(i);
        if (button == 1 && cursor.getItem() instanceof BundleItem && !target.hasItem() && cursor.has(DataComponents.BUNDLE_CONTENTS)
                && ArmorTransactions.canUseBundle.test(cursor)) {
            BundleContents contents = cursor.get(DataComponents.BUNDLE_CONTENTS);
            if (contents == null || target.hasItem() || request.selection() < -1 || request.selection() >= contents.size()) {
                return false;
            }
            BundleContents.Mutable bundle = new BundleContents.Mutable(contents);
            if (request.selection() != contents.getSelectedItemIndex()) {
                bundle.toggleSelectedItem(request.selection());
            }
            ItemStack item = bundle.removeOne();
            if (item == null || !item.isItemEnabled(player.level().enabledFeatures()) || !target.mayPlace(item)) {
                return false;
            }
            if (allowed(i, item)) {
                after[i] = item.split(target.getMaxStackSize(item));
                int left = item.getCount();
                if (left > 0 && bundle.tryInsert(item) != left) {
                    return false;
                }
                bundleSound = left == 0;
                cursor.set(DataComponents.BUNDLE_CONTENTS, bundle.toImmutable());
            }
            return true;
        }
        if (!target.mayPlace(cursor)) {
            return false;
        }
        if (target.hasItem()) {
            if (ItemStack.isSameItemSameComponents(after[i], cursor) || cursor.getCount() > target.getMaxStackSize(cursor)) {
                return false;
            }
            if (allowed(i, cursor)) {
                ItemStack old = after[i];
                after[i] = cursor;
                cursor = old;
            }
        } else if (allowed(i, cursor)) {
            after[i] = cursor.split(button == 1 ? 1 : target.getMaxStackSize(cursor));
        }
        return true;
    }

    private boolean shiftAll(int i, int from) {
        if (from < 5 || from > 45 || from < 9 && from != i || after[from].isEmpty()
                || player.getEquipmentSlotForItem(after[from]) != Inventory.EQUIPMENT_SLOT_MAPPING.get(menu.getSlot(i).getContainerSlot())) {
            return false;
        }
        ItemStack match = after[from].copy();
        if (!after[i].isEmpty()) {
            if (from != i) {
                return false;
            }
            store(after[i], 9, 45, i);
        }
        for (int slot = 9; slot <= 45; slot++) {
            ItemStack source = after[slot];
            if (!ItemStack.isSameItemSameComponents(source, match) || !menu.getSlot(slot).mayPickup(player)) {
                continue;
            }
            if (after[i].isEmpty()) {
                if (!menu.getSlot(i).mayPlace(source) || !source.isItemEnabled(player.level().enabledFeatures())) {
                    return false;
                }
                if (!allowed(i, source)) {
                    // The loop can start by removing worn armor. Reject the whole gesture.
                    for (int j = 5; j <= 45; j++) {
                        after[j] = menu.getSlot(j).getItem().copy();
                    }
                    return true;
                }
                after[i] = source.split(1);
            }
            store(source, slot < 36 ? 36 : 9, slot >= 36 && slot < 45 ? 36 : 45, slot);
        }
        return true;
    }

    private boolean transfer(int i, int from) {
        if (from < 9 || from > 45 || !valid(from) || !menu.getSlot(from).mayPickup(player)) {
            return false;
        }
        Slot target = menu.getSlot(i);
        ItemStack source = after[from];
        boolean swap = request.action() == Action.SWAP;
        if (source.isEmpty() || !source.isItemEnabled(player.level().enabledFeatures()) || !target.mayPlace(source)
                || !swap && target.hasItem() || request.action() == Action.TOUCH && !cursor.isEmpty()) {
            return false;
        }
        if (request.action() == Action.SHIFT && player.getEquipmentSlotForItem(source)
                != Inventory.EQUIPMENT_SLOT_MAPPING.get(target.getContainerSlot())) {
            return false;
        }
        if (!allowed(i, source)) {
            return true;
        }
        ItemStack old = after[i];
        after[i] = source.split(1);
        if (swap && !old.isEmpty()) {
            if (source.isEmpty()) {
                after[from] = old;
            } else {
                // Never use Inventory.add (Creative can discard overflow).
                store(old, 36, 45, from);
                store(old, 9, 36, from);
                if (!old.isEmpty()) {
                    return false;
                }
            }
        } else if (request.action() == Action.SHIFT && !source.isEmpty()) {
            // The next quickMoveStack iteration sees an occupied armor slot.
            store(source, from < 36 ? 36 : 9, from == 45 || from < 36 ? 45 : 36, from);
        }
        return true;
    }

    private void store(ItemStack stack, int start, int end, int skip) {
        for (int pass = 0; pass < 2 && !stack.isEmpty(); pass++) {
            for (int i = start; i < end && !stack.isEmpty(); i++) {
                Slot slot = menu.getSlot(i);
                ItemStack existing = after[i];
                if (i == skip || !valid(i) || !slot.mayPlace(stack)) {
                    continue;
                }
                if (pass == 0 && ItemStack.isSameItemSameComponents(existing, stack)) {
                    int count = Math.min(stack.getCount(), slot.getMaxStackSize(stack) - existing.getCount());
                    if (count > 0) {
                        existing.grow(count);
                        stack.shrink(count);
                    }
                } else if (pass == 1 && existing.isEmpty()) {
                    after[i] = stack.split(slot.getMaxStackSize(stack));
                }
            }
        }
    }

    private boolean drag(long mask) {
        int type = request.button();
        if (type < 0 || type > 2 || cursor.isEmpty() || type != 2 && Long.bitCount(mask) > cursor.getCount()) {
            return false;
        }
        // A single clone drag re-enters PICKUP with button 2, which vanilla ignores.
        if (Long.bitCount(mask) == 1) {
            int i = Long.numberOfTrailingZeros(mask);
            return type != 2 && valid(i) && menu.getSlot(i).mayPickup(player) && menu.getSlot(i).mayPlace(cursor)
                    && pickup(i, type);
        }
        List<Integer> slots = new ArrayList<>();
        for (int i = 5; i <= 45; i++) {
            if ((mask & 1L << i) == 0) {
                continue;
            }
            Slot slot = menu.getSlot(i);
            if (!valid(i) || !slot.mayPlace(cursor) || !slot.mayPickup(player)
                    || !menu.canDragTo(slot) || !AbstractContainerMenu.canItemQuickReplace(slot, cursor, true)) {
                return false;
            }
            if (after[i].getCount() < slot.getMaxStackSize(cursor) && allowed(i, cursor)) {
                slots.add(i);
            }
        }
        if (slots.size() == 1 && type < 2) {
            int index = slots.getFirst();
            if (after[index].isEmpty() || ArmorTransactions.armorIndex(index)) {
                return pickup(index, type);
            }
        }
        int left = cursor.getCount();
        for (int index : slots) {
            int old = after[index].getCount();
            int amount = AbstractContainerMenu.getQuickCraftPlaceCount(slots.size(), type, cursor);
            int count = Math.min(old + amount, menu.getSlot(index).getMaxStackSize(cursor));
            after[index] = cursor.copyWithCount(count);
            left -= count - old;
        }
        cursor.setCount(Math.max(0, left));
        return true;
    }

    CreativeArmorResult result(long token) {
        long mask = 0;
        List<ItemStack> delta = new ArrayList<>();
        for (int i = 5; i <= 45; i++) {
            if (!ItemStack.matches(after[i], menu.getSlot(i).getItem())) {
                mask |= 1L << i;
                delta.add(after[i].copy());
            }
        }
        return new CreativeArmorResult(request.id(), token, CreativeArmorResult.Phase.DONE, mask, delta, cursor.copy());
    }

    void feedback() {
        if (bundleSound) {
            ArmorTransactions.bundleSound(player);
        }
        if (!denied.isEmpty()) {
            ArmorTransactions.notifyPlayer(player, denied);
        }
    }
}
