package io.github.emberbocor.mythbound.core;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest.Action;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult.Phase;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** One main-thread transaction per player. Only undelivered cursor contents survive a session. */
public final class CreativeArmorSession {
    // A respawn replaces the character attachment but keeps the play connection.
    // Only the old token may settle. Never carry the old inventory plan across that boundary.
    private static final Map<ServerGamePacketListenerImpl, CreativeArmorSession> ACTIVE = new WeakHashMap<>();

    private CreativeDelivery delivery = CreativeDelivery.EMPTY;
    // Until COMMIT the cursor still belongs to the client. Never save this preparation.
    private CreativeDelivery fallback = CreativeDelivery.EMPTY;
    private long lastId;
    private long token;
    private CreativeArmorRequest pending;
    private List<ItemStack> before = List.of();
    private int selected;
    private int state;
    private int started;
    private boolean committed;
    private long changed;

    public boolean busy() {
        // A token retained after expiration can only settle the cursor, not write slots.
        return pending != null && (committed || !before.isEmpty());
    }

    public CreativeDelivery delivery() {
        return delivery;
    }

    public void restore(CreativeDelivery saved) {
        if (delivery.isEmpty()) {
            delivery = saved.copy();
        }
    }

    public void invalidate(ServerPlayer player) {
        CreativeArmorSession old = ACTIVE.get(player.connection);
        if (old != null && old != this) {
            if (!delivery.isEmpty() && !delivery.sameValue(old.delivery)) {
                ACTIVE.remove(player.connection);
                return;
            }
            lastId = old.lastId;
            fallback = old.fallback;
            token = old.token;
            pending = old.pending;
            committed = old.committed;
            restore(old.delivery);
            ACTIVE.put(player.connection, this);
        }
        before = List.of();
        changed = 0;
    }

    public void leave(ServerPlayer player) {
        ACTIVE.remove(player.connection);
        pending = null;
        fallback = CreativeDelivery.EMPTY;
        before = List.of();
        committed = false;
        lastId = 0;
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && player.hasInfiniteMaterials()
                && player.containerMenu == player.inventoryMenu && player.inventoryMenu.getCarried().isEmpty();
    }

    public void handle(ServerPlayer player, CreativeArmorRequest request) {
        if (player.connection.player != player || !Services.PLATFORM.supportsCreativeArmor(player)) {
            return;
        }
        if (request.action() == Action.CANCEL || request.action() == Action.ACK || request.action() == Action.COMMIT) {
            if (pending == null || pending.id() != request.id() || request.token() != token) {
                return;
            }
            if (request.action() == Action.COMMIT) {
                if (!committed) {
                    commit(player);
                }
            } else if (request.action() == Action.CANCEL || committed) {
                if (request.action() == Action.ACK) {
                    delivery = CreativeDelivery.EMPTY;
                }
                if (committed && request.action() == Action.CANCEL) {
                    // A timeout may have discarded DONE. Re-send current values, never an old delta.
                    InventoryMenu menu = player.inventoryMenu;
                    for (int i = 5; i <= 45; i++) {
                        if ((changed & 1L << i) != 0) {
                            player.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId,
                                    menu.incrementStateId(), i, menu.getSlot(i).getItem().copy()));
                        }
                    }
                }
                ACTIVE.remove(player.connection);
                pending = null;
                fallback = CreativeDelivery.EMPTY;
                committed = false;
                before = List.of();
            }
            return;
        }

        ItemStack cursor = request.cursor();
        if (request.id() <= lastId || request.token() != 0 || committed || !delivery.isEmpty() || !eligible(player)
                || !cursor.isEmpty() && (cursor.getCount() > cursor.getMaxStackSize()
                || !cursor.isItemEnabled(player.level().enabledFeatures()))) {
            stop(player, request.id(), 0);
            return;
        }
        var prepared = CreativeDelivery.prepare(player.registryAccess(), cursor);
        if (prepared.isEmpty()) {
            stop(player, request.id(), 0);
            return;
        }
        fallback = prepared.get();
        lastId = request.id();
        token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        selected = player.getInventory().getSelectedSlot();
        state = player.inventoryMenu.getStateId();
        started = player.tickCount;
        pending = request;
        before = IntStream.rangeClosed(5, 45).mapToObj(i -> player.inventoryMenu.getSlot(i).getItem().copy()).toList();
        CreativeArmorResult ready = new CreativeArmorResult(lastId, token, Phase.READY,
                CreativeArmorResult.PLAYER_SLOTS, before, ItemStack.EMPTY);
        if (fits(player, ready)) {
            ACTIVE.put(player.connection, this);
            Services.PLATFORM.sendToPlayer(player, ready);
        } else {
            ACTIVE.remove(player.connection);
            pending = null;
            fallback = CreativeDelivery.EMPTY;
            before = List.of();
            stop(player, lastId, 0);
        }
    }

    private static boolean fits(ServerPlayer player, CreativeArmorResult result) {
        RegistryFriendlyByteBuf buffer = Services.PLATFORM.creativeBuffer(player.registryAccess());
        try {
            CreativeArmorResult.STREAM_CODEC.encode(buffer, result);
            return buffer.readableBytes() <= 1000000;
        } catch (RuntimeException invalid) {
            return false;
        } finally {
            buffer.release();
        }
    }

    private static void stop(ServerPlayer player, long id, long token) {
        Services.PLATFORM.sendToPlayer(player, new CreativeArmorResult(id, token, Phase.STOP, 0, List.of(), ItemStack.EMPTY));
    }

    private boolean unchanged(ServerPlayer player) {
        if (before.isEmpty() || !eligible(player) || player.getInventory().getSelectedSlot() != selected
                || player.inventoryMenu.getStateId() != state || player.tickCount - started > 200) {
            return false;
        }
        for (int i = 5; i <= 45; i++) {
            if (!ItemStack.matches(before.get(i - 5), player.inventoryMenu.getSlot(i).getItem())) {
                return false;
            }
        }
        return true;
    }

    private void commit(ServerPlayer player) {
        CreativeArmorPlan plan = new CreativeArmorPlan(player, pending);
        boolean valid = unchanged(player) && plan.simulate();
        CreativeArmorResult result = valid ? plan.result(token) : null;
        Optional<CreativeDelivery> prepared = result != null && fits(player, result)
                ? CreativeDelivery.prepare(player.registryAccess(), result.cursor())
                : Optional.empty();
        committed = true;
        changed = 0;
        before = List.of();
        delivery = prepared.orElse(fallback);
        fallback = CreativeDelivery.EMPTY;
        if (result == null || prepared.isEmpty()) {
            stop(player, lastId, token);
            return;
        }

        changed = result.mask();
        InventoryMenu menu = player.inventoryMenu;
        int offset = 0;
        for (int i = 5; i <= 45; i++) {
            if ((result.mask() & 1L << i) != 0) {
                ItemStack stack = result.slots().get(offset++);
                menu.getSlot(i).setByPlayer(stack.copy());
                menu.setRemoteSlot(i, stack);
            }
        }
        Services.PLATFORM.sendToPlayer(player, result);
        menu.broadcastChanges();
        plan.feedback();
    }

    public void tick(ServerPlayer player) {
        if (pending != null && !committed && !before.isEmpty() && (!eligible(player) || player.tickCount - started > 200)) {
            // Keep the token for a late COMMIT, but release the large snapshot.
            before = List.of();
        }
        ItemStack item = delivery.ready();
        if (pending != null || item.isEmpty() || !player.isAlive() || player.containerMenu != player.inventoryMenu) {
            return;
        }
        for (int i = 9; i <= 44; i++) {
            Slot slot = player.inventoryMenu.getSlot(i);
            if (!slot.hasItem() && slot.mayPlace(item) && item.getCount() <= slot.getMaxStackSize(item)) {
                slot.setByPlayer(item);
                delivery = CreativeDelivery.EMPTY;
                player.inventoryMenu.broadcastChanges();
                return;
            }
        }
    }

    /** M24 sees a single already-validated Creative packet, without a related source slot. */
    public static boolean rejectPacket(ServerPlayer player, int index, ItemStack stack) {
        if (!ArmorTransactions.armorIndex(index) || stack.isEmpty()) {
            return false;
        }
        InventoryMenu menu = player.inventoryMenu;
        Slot slot = menu.getSlot(index);
        var equipment = Inventory.EQUIPMENT_SLOT_MAPPING.get(slot.getContainerSlot());
        if (slot.container != player.getInventory() || equipment == null || index != 8 - equipment.getIndex()
                || !ArmorTransactions.blocked(player, equipment, stack)) {
            return false;
        }
        if (!ItemStack.matches(slot.getItem(), stack)) {
            player.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId, menu.incrementStateId(),
                    index, slot.getItem().copy()));
            ArmorTransactions.notifyPlayer(player, stack);
        }
        return true;
    }
}
