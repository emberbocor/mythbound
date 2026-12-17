package io.github.emberbocor.mythbound.core.client;

import io.github.emberbocor.mythbound.core.network.RecoveryReply;
import io.github.emberbocor.mythbound.core.network.RecoveryReply.Status;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate;
import io.github.emberbocor.mythbound.core.network.RecoveryUpdate.Phase;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Reserve only the affected player slots while earlier Creative writes drain to the server. */
final class RecoveryClient {
    private static LocalPlayer owner;
    private static long token;
    private static long mask;

    private RecoveryClient() {
    }

    static boolean active() {
        return owner != null && owner == Minecraft.getInstance().player;
    }

    static void tick() {
        if (!active() || !owner.hasInfiniteMaterials()) {
            owner = null;
        }
    }

    static boolean conflicts(CreativeModeInventoryScreen screen, Slot slot, int button, ContainerInput input) {
        if (!active()) {
            return false;
        }
        // These gestures can select multiple destinations after the first click.
        if (input == ContainerInput.QUICK_MOVE || input == ContainerInput.PICKUP_ALL || input == ContainerInput.QUICK_CRAFT) {
            return true;
        }
        if (input == ContainerInput.SWAP && button >= 0 && button < 9 && (mask & 1L << (36 + button)) != 0) {
            return true;
        }
        if (slot == null || slot.container != owner.getInventory()) {
            return false;
        }
        int i = slot.getContainerSlot();
        if (!screen.isInventoryOpen() && i >= 0 && i < 9) {
            i += 36;
        }
        return i >= 5 && i <= 44 && (mask & 1L << i) != 0;
    }

    private static boolean matches(LocalPlayer player, RecoveryUpdate update) {
        int offset = 0;
        for (int i = 5; i <= 44; i++) {
            if ((update.mask() & 1L << i) != 0
                    && !ItemStack.matches(player.inventoryMenu.getSlot(i).getItem(), update.slots().get(offset++))) {
                return false;
            }
        }
        return true;
    }

    static void receive(RecoveryUpdate update) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !ClientServices.PLATFORM.supportsRecovery()) {
            return;
        }
        if (update.phase() == Phase.PREPARE) {
            if (!player.hasInfiniteMaterials() || CreativeArmorClient.busy() || active()
                    || mc.screen instanceof CreativeModeInventoryScreen && !matches(player, update)) {
                reply(update.token(), Status.BUSY);
                return;
            }
            owner = player;
            token = update.token();
            mask = update.mask();
            reply(token, Status.READY);
        } else if (owner == player && token == update.token()) {
            if (update.phase() == Phase.DONE && (update.mask() & ~mask) == 0) {
                Runnable apply = () -> {
                    int offset = 0;
                    for (int i = 5; i <= 44; i++) {
                        if ((update.mask() & 1L << i) != 0) {
                            player.inventoryMenu.getSlot(i).set(update.slots().get(offset++).copy());
                        }
                    }
                    player.inventoryMenu.broadcastChanges();
                };
                if (mc.screen instanceof CreativeArmorClient.ListenerAccess access) {
                    access.mythbound$publish(apply);
                } else {
                    apply.run();
                }
                reply(token, Status.ACK);
            }
            owner = null;
        }
    }

    private static void reply(long id, Status status) {
        ClientServices.PLATFORM.sendToServer(new RecoveryReply(id, status));
    }
}
