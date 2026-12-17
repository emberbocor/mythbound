package io.github.emberbocor.mythbound.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import io.github.emberbocor.mythbound.core.data.Definitions;
import io.github.emberbocor.mythbound.core.network.RecoveryReply;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate.Phase;
import io.github.emberbocor.mythbound.core.platform.Services;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** End-of-tick recovery. Only coordination state survives a tick, never a queued item. */
public final class EquipmentRecovery {
    private static final List<EquipmentSlot> ORDER = List.of(EquipmentSlot.CHEST, EquipmentSlot.HEAD,
            EquipmentSlot.LEGS, EquipmentSlot.FEET);
    private static final Map<ServerPlayer, EquipmentRecovery> sessions = new WeakHashMap<>();

    private boolean full;
    private long token;
    private long reserved;
    private int started;
    private boolean ready;
    private boolean sent;

    private EquipmentRecovery() {
    }

    public static boolean hasConflict(ServerPlayer player) {
        for (EquipmentSlot slot : ORDER) {
            if (NaturalWingsEquipment.blocks(true, slot, player.getItemBySlot(slot))) {
                return true;
            }
        }
        return false;
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.hasDisconnected() && !player.isChangingDimension()
                && player.connection.player == player && player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player
                && Definitions.ready(player.level().getServer()) && AbilityRuntime.state(player).flight.naturalWings();
    }

    public static boolean pending(ServerPlayer player) {
        EquipmentRecovery state = sessions.get(player);
        return state != null && state.token != 0;
    }

    static void remove(ServerPlayer player) {
        EquipmentRecovery state = sessions.remove(player);
        if (state != null && state.token != 0 && !player.hasDisconnected()) {
            state.cancel(player);
        }
    }

    public static void reply(ServerPlayer player, RecoveryReply reply) {
        EquipmentRecovery state = sessions.get(player);
        if (state == null || state.token == 0 || state.token != reply.token() || player.connection.player != player) {
            return;
        }
        switch (reply.status()) {
            case READY -> state.ready = !state.sent;
            case BUSY -> {
                if (!state.sent) {
                    state.token = 0;
                }
            }
            case ACK -> {
                if (state.sent) {
                    state.token = 0;
                }
            }
        }
    }

    private void cancel(ServerPlayer player) {
        Services.PLATFORM.sendToPlayer(player, new RecoveryUpdate(token, Phase.CANCEL, 0, List.of()));
        token = 0;
    }

    static void tick(ServerPlayer player) {
        if (!eligible(player)) {
            remove(player);
            return;
        }
        if (!hasConflict(player)) {
            EquipmentRecovery state = sessions.get(player);
            if (state == null || !state.sent || state.token == 0 || player.tickCount - state.started > 200) {
                remove(player);
            } else {
                state.full = false;
            }
            return;
        }
        EquipmentRecovery state = sessions.computeIfAbsent(player, ignored -> new EquipmentRecovery());
        state.recover(player);
    }

    private void recover(ServerPlayer player) {
        boolean creative = player.hasInfiniteMaterials();
        if (token != 0) {
            if (!creative || player.tickCount - started > 200) {
                cancel(player);
                return;
            }
            if (sent || !ready) {
                return;
            }
        }
        if (CharacterService.get(player).creative.busy()) {
            if (token != 0) {
                cancel(player);
            }
            return;
        }

        List<Move> moves = plan(player);
        if (moves.isEmpty()) {
            if (token != 0) {
                cancel(player);
            }
            notify(player, true);
            return;
        }
        if (creative) {
            if (!Services.PLATFORM.supportsRecovery(player)) {
                return;
            }
            RecoveryUpdate proposed = update(token, moves);
            if (token == 0) {
                token = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
                reserved = proposed.mask();
                started = player.tickCount;
                ready = false;
                sent = false;
                List<ItemStack> before = new ArrayList<>();
                for (int i = 5; i <= 44; i++) {
                    if ((reserved & 1L << i) != 0) {
                        before.add(player.inventoryMenu.getSlot(i).getItem().copy());
                    }
                }
                RecoveryUpdate prepare = new RecoveryUpdate(token, Phase.PREPARE, reserved, before);
                if (fits(player, prepare)) {
                    Services.PLATFORM.sendToPlayer(player, prepare);
                } else {
                    token = 0;
                }
                return;
            }
            // Replanned from live slots after all Creative packets preceding READY.
            if ((proposed.mask() & ~reserved) != 0 || !fits(player, proposed)) {
                cancel(player);
                return;
            }
        }

        List<Move> applied = new ArrayList<>();
        for (Move move : moves) {
            if (move.valid(player) && player.hasInfiniteMaterials() == creative) {
                move.apply(player);
                applied.add(move);
            }
        }
        if (applied.isEmpty()) {
            if (creative) {
                cancel(player);
            }
            return;
        }

        RecoveryUpdate result = update(token, applied);
        InventoryMenu menu = player.inventoryMenu;
        int offset = 0;
        for (int i = 5; i <= 44; i++) {
            if ((result.mask() & 1L << i) == 0) {
                continue;
            }
            ItemStack value = result.slots().get(offset++);
            menu.setRemoteSlot(i, value);
            if (creative) {
                int index = menu.getSlot(i).getContainerSlot();
                player.containerMenu.findSlot(player.getInventory(), index)
                        .ifPresent(slot -> player.containerMenu.setRemoteSlot(slot, value));
            } else {
                player.connection.send(new ClientboundContainerSetSlotPacket(menu.containerId,
                        menu.incrementStateId(), i, value));
            }
        }
        if (creative) {
            sent = true;
            Services.PLATFORM.sendToPlayer(player, result);
        }
        player.containerMenu.broadcastChanges();
        notify(player, hasConflict(player));
    }

    private void notify(ServerPlayer player, boolean blocked) {
        if (!blocked || !full) {
            player.sendSystemMessage(Component.translatable(blocked
                    ? "mythbound.message.wings_full" : "mythbound.message.wings_returned"), true);
        }
        full = blocked;
    }

    private record Change(int index, ItemStack before, ItemStack after) {
    }

    private record Move(EquipmentSlot slot, ItemStack source, List<Change> changes) {
        boolean valid(ServerPlayer player) {
            Inventory inventory = player.getInventory();
            for (Change change : changes) {
                Slot target = player.inventoryMenu.getSlot(change.index);
                if (!storage(inventory, target, source) || !ItemStack.matches(target.getItem(), change.before)
                        || change.after.getCount() > target.getMaxStackSize(source)) {
                    return false;
                }
            }
            ItemStack actual = player.getItemBySlot(slot);
            return eligible(player) && ItemStack.matches(source, actual)
                    && NaturalWingsEquipment.blocks(true, slot, actual);
        }

        void apply(ServerPlayer player) {
            // Plain Inventory writes have no equipment callback. Notify only after storage is complete.
            Inventory inventory = player.getInventory();
            for (Change change : changes) {
                int index = player.inventoryMenu.getSlot(change.index).getContainerSlot();
                inventory.setItem(index, change.after.copy());
            }
            player.setItemSlot(slot, ItemStack.EMPTY);
            inventory.setChanged();
        }
    }

    private static boolean storage(Inventory inventory, Slot slot, ItemStack source) {
        int index = slot.getContainerSlot();
        return slot.container == inventory && index >= 0 && index < Inventory.INVENTORY_SIZE
                && slot.index == (index < 9 ? index + 36 : index) && slot.isActive() && slot.mayPlace(source)
                && inventory.canPlaceItem(index, source);
    }

    private static List<Move> plan(ServerPlayer player) {
        List<Move> moves = new ArrayList<>();
        Map<Integer, ItemStack> planned = new HashMap<>();
        for (EquipmentSlot slot : ORDER) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!NaturalWingsEquipment.blocks(true, slot, worn)) {
                continue;
            }
            ItemStack source = worn.copy();
            int remaining = source.getCount();
            List<Change> changes = new ArrayList<>();
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int i = 9; i <= 44 && remaining > 0; i++) {
                    Slot target = player.inventoryMenu.getSlot(i);
                    ItemStack current = planned.getOrDefault(i, target.getItem());
                    if (current.isEmpty() != (pass == 1) || !storage(player.getInventory(), target, source)
                            || !current.isEmpty() && !ItemStack.isSameItemSameComponents(current, source)) {
                        continue;
                    }
                    int amount = Math.min(remaining, target.getMaxStackSize(source) - current.getCount());
                    if (amount > 0) {
                        changes.add(new Change(i, current.copy(), source.copyWithCount(current.getCount() + amount)));
                        remaining -= amount;
                    }
                }
            }
            if (remaining == 0) {
                moves.add(new Move(slot, source, changes));
                for (Change change : changes) {
                    planned.put(change.index, change.after);
                }
            }
        }
        return moves;
    }

    private static RecoveryUpdate update(long token, List<Move> moves) {
        Map<Integer, ItemStack> values = new java.util.TreeMap<>();
        long mask = 0;
        for (Move move : moves) {
            int armor = 8 - move.slot.getIndex();
            values.put(armor, ItemStack.EMPTY);
            mask |= 1L << armor;
            for (Change change : move.changes) {
                values.put(change.index, change.after);
                mask |= 1L << change.index;
            }
        }
        return new RecoveryUpdate(token, Phase.DONE, mask, List.copyOf(values.values()));
    }

    private static boolean fits(ServerPlayer player, RecoveryUpdate update) {
        RegistryFriendlyByteBuf buffer = Services.PLATFORM.creativeBuffer(player.registryAccess());
        try {
            RecoveryUpdate.STREAM_CODEC.encode(buffer, update);
            return buffer.readableBytes() <= 1000000;
        } catch (RuntimeException invalid) {
            return false;
        } finally {
            buffer.release();
        }
    }
}
