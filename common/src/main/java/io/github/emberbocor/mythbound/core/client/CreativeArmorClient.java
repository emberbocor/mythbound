package io.github.emberbocor.mythbound.core.client;

import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import io.github.emberbocor.mythbound.core.ArmorTransactions;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest;
import io.github.emberbocor.mythbound.core.network.CreativeArmorRequest.Action;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult;
import io.github.emberbocor.mythbound.core.network.CreativeArmorResult.Phase;
import io.github.emberbocor.mythbound.core.platform.ClientServices;
import io.github.emberbocor.mythbound.core.platform.Services;
import io.github.emberbocor.mythbound.core.client.screen.CharacterButton;
import io.github.emberbocor.mythbound.core.client.screen.CharacterScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;

/** The Creative cursor is local. Freeze the original until a matching server decision arrives. */
public final class CreativeArmorClient {
    public interface ListenerAccess {
        void mythbound$publish(Runnable update);
    }

    private static CreativeArmorClient pending;
    private static long sequence;

    private final CreativeModeInventoryScreen screen;
    private final LocalPlayer owner;
    private final CreativeArmorRequest request;
    private final List<ItemStack> before;
    private final int selected;
    private final long started = Util.getMillis();
    private long token;
    private boolean closing;
    private Screen next;
    private boolean detached;

    private CreativeArmorClient(CreativeModeInventoryScreen screen, LocalPlayer owner, CreativeArmorRequest request) {
        this.screen = screen;
        this.owner = owner;
        this.request = request;
        selected = owner.getInventory().getSelectedSlot();
        before = IntStream.rangeClosed(5, 45).mapToObj(i -> owner.inventoryMenu.getSlot(i).getItem().copy()).toList();
    }

    private static int index(CreativeModeInventoryScreen screen, Slot slot) {
        if (slot == null || !screen.isInventoryOpen()) {
            return -1;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        int i = slot.getContainerSlot();
        return player != null && i >= 5 && i <= 45 && slot.container == player.getInventory()
                && screen.getMenu().getSlot(i) == slot && player.inventoryMenu.getSlot(i).container == slot.container ? i : -1;
    }

    public static boolean click(CreativeModeInventoryScreen screen, Slot slot, int button, ContainerInput input,
                                Set<Slot> drag) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (RecoveryClient.conflicts(screen, slot, button, input)) {
            return true;
        }
        if (player == null || !screen.isInventoryOpen()) {
            return false;
        }
        int i = index(screen, slot);
        ItemStack cursor = player.inventoryMenu.getCarried();
        if (input == ContainerInput.QUICK_CRAFT && AbstractContainerMenu.getQuickcraftHeader(button) == 0) {
            long mask = 0;
            boolean unknown = false;
            for (Slot target : drag) {
                int dest = index(screen, target);
                if (dest < 0) {
                    unknown = true;
                } else {
                    mask |= 1L << dest;
                }
            }
            return (mask & 0x1e0L) != 0 && (unknown || start(screen, Action.DRAG, 0,
                    AbstractContainerMenu.getQuickcraftType(button), mask));
        }
        if (input == ContainerInput.QUICK_MOVE && i >= 9 && slot.hasItem()) {
            EquipmentSlot armor = player.getEquipmentSlotForItem(slot.getItem());
            int target = 8 - armor.getIndex();
            return armor.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && !player.inventoryMenu.getSlot(target).hasItem()
                    && start(screen, Action.SHIFT, i, button, 1L << target);
        }
        if (!ArmorTransactions.armorIndex(i)) {
            return false;
        }
        if (input == ContainerInput.SWAP && (button == 40 || button >= 0 && button < 9)
                && !player.getInventory().getItem(button).isEmpty()) {
            return start(screen, Action.SWAP, 0, button, 1L << i);
        }
        if (input != ContainerInput.PICKUP || cursor.isEmpty()) {
            return false;
        }
        Slot real = player.inventoryMenu.getSlot(i);
        boolean bundle = button == 1 && cursor.getItem() instanceof BundleItem && ArmorTransactions.canUseBundle.test(cursor);
        if (bundle && !real.hasItem() && cursor.has(DataComponents.BUNDLE_CONTENTS)) {
            return start(screen, Action.PICKUP, 0, button, 1L << i);
        }
        if (button == 0 && real.hasItem() && (cursor.getItem() instanceof BundleItem && cursor.has(DataComponents.BUNDLE_CONTENTS)
                && ArmorTransactions.canUseBundle.test(cursor) || real.getItem().getItem() instanceof BundleItem
                && real.getItem().has(DataComponents.BUNDLE_CONTENTS) && ArmorTransactions.canUseBundle.test(real.getItem()))) {
            // Primary bundle clicks collect items rather than replacing armor.
            return false;
        }
        return real.mayPlace(cursor) && (!real.hasItem() || !ItemStack.isSameItemSameComponents(real.getItem(), cursor)
                && cursor.getCount() <= real.getMaxStackSize(cursor)) && start(screen, Action.PICKUP, 0, button, 1L << i);
    }

    public static boolean shiftAll(CreativeModeInventoryScreen screen, Slot hovered, ItemStack match) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || index(screen, hovered) < 5 || match.isEmpty()) {
            return false;
        }
        EquipmentSlot armor = player.getEquipmentSlotForItem(match);
        if (armor.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
            return false;
        }
        int dest = 8 - armor.getIndex();
        Slot worn = player.inventoryMenu.getSlot(dest);
        if (worn.hasItem() && !ItemStack.isSameItemSameComponents(match, worn.getItem())) {
            return false;
        }
        for (int i = 5; i <= 45; i++) {
            Slot slot = player.inventoryMenu.getSlot(i);
            if (slot.mayPickup(player) && ItemStack.isSameItemSameComponents(match, slot.getItem())) {
                return start(screen, Action.SHIFT_ALL, i, 0, 1L << dest);
            }
        }
        return false;
    }

    public static boolean touch(CreativeModeInventoryScreen screen, Slot source, Slot target, int button) {
        if (RecoveryClient.conflicts(screen, source, button, ContainerInput.PICKUP)
                || RecoveryClient.conflicts(screen, target, button, ContainerInput.PICKUP)) {
            return true;
        }
        int dest = index(screen, target);
        int from = index(screen, source);
        return ArmorTransactions.armorIndex(dest) && source != target && source != null && source.hasItem()
                && (from < 9 || start(screen, Action.TOUCH, from, button, 1L << dest));
    }

    private static int selection(ItemStack stack) {
        BundleContents contents = stack.get(DataComponents.BUNDLE_CONTENTS);
        return contents == null ? -1 : contents.getSelectedItemIndex();
    }

    private static boolean start(CreativeModeInventoryScreen screen, Action action, int source, int button, long mask) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (pending != null || RecoveryClient.active() || player == null || !ClientServices.PLATFORM.supportsCreativeArmor()) {
            return true;
        }
        ItemStack cursor = player.inventoryMenu.getCarried().copy();
        CreativeArmorRequest request = new CreativeArmorRequest(++sequence, 0, action, source, button, mask, selection(cursor), cursor);
        RegistryFriendlyByteBuf buffer = Services.PLATFORM.creativeBuffer(player.registryAccess());
        try {
            CreativeArmorRequest.STREAM_CODEC.encode(buffer, request);
            if (buffer.readableBytes() > 30000) {
                return true;
            }
        } catch (RuntimeException invalid) {
            return true;
        } finally {
            buffer.release();
        }
        pending = new CreativeArmorClient(screen, player, request);
        ClientServices.PLATFORM.sendToServer(request);
        return true;
    }

    private boolean sameCursor() {
        ItemStack stack = owner.inventoryMenu.getCarried();
        return ItemStack.matches(stack, request.cursor());
    }

    private boolean current() {
        Minecraft mc = Minecraft.getInstance();
        return !detached && mc.screen == screen && mc.player == owner && owner.containerMenu == screen.getMenu()
                && owner.isAlive() && owner.hasInfiniteMaterials() && owner.connection == mc.getConnection();
    }

    private boolean matches(List<ItemStack> stacks) {
        if (stacks.size() != before.size() || !current() || !screen.isInventoryOpen() || !sameCursor()
                || selection(owner.inventoryMenu.getCarried()) != request.selection() || selected != owner.getInventory().getSelectedSlot()) {
            return false;
        }
        for (int i = 0; i < before.size(); i++) {
            if (!ItemStack.matches(before.get(i), stacks.get(i))
                    || !ItemStack.matches(before.get(i), owner.inventoryMenu.getSlot(i + 5).getItem())) {
                return false;
            }
        }
        return true;
    }

    private void control(Action action) {
        if (Minecraft.getInstance().getConnection() == owner.connection && owner.connection.getConnection().isConnected()) {
            ClientServices.PLATFORM.sendToServer(CreativeArmorRequest.control(request.id(), token, action));
        }
    }

    public static void receive(CreativeArmorResult result) {
        CreativeArmorClient active = pending;
        if (active == null || active.request.id() != result.id()) {
            return;
        }
        if (result.phase() == Phase.READY) {
            if (active.token == 0 && result.token() != 0) {
                active.token = result.token();
                if (active.matches(result.slots())) {
                    active.control(Action.COMMIT);
                } else {
                    active.control(Action.CANCEL);
                    active.finish();
                }
            }
        } else if (active.token == result.token()) {
            active.complete(result);
        }
    }

    private void complete(CreativeArmorResult result) {
        Minecraft mc = Minecraft.getInstance();
        if (result.phase() == Phase.DONE && mc.player == owner && mc.getConnection() == owner.connection) {
            Runnable update = () -> {
                int offset = 0;
                for (int i = 5; i <= 45; i++) {
                    if ((result.mask() & 1L << i) != 0) {
                        ItemStack value = result.slots().get(offset++);
                        Slot slot = owner.inventoryMenu.getSlot(i);
                        if (ItemStack.matches(slot.getItem(), before.get(i - 5))) {
                            slot.set(value.copy());
                        }
                    }
                }
                owner.inventoryMenu.broadcastChanges();
            };
            if (mc.screen instanceof ListenerAccess access) {
                access.mythbound$publish(update);
            } else {
                update.run();
            }
        }
        if (token != 0) {
            if (current() && sameCursor()) {
                if (result.phase() == Phase.DONE && !ItemStack.matches(request.cursor(), result.cursor())) {
                    owner.inventoryMenu.setCarried(result.cursor().copy());
                }
                control(Action.ACK);
            } else {
                detach();
            }
        }
        finish();
    }

    static boolean busy() {
        return pending != null;
    }

    public static boolean frozen(CreativeModeInventoryScreen screen) {
        return pending != null && pending.owner == Minecraft.getInstance().player
                && (screen == pending.screen || pending.token != 0);
    }

    public static boolean deferClose(LocalPlayer player) {
        if (pending == null || !pending.current() || pending.owner != player
                || player.portalProcess != null && player.portalProcess.isInsidePortalThisTick()) {
            return false;
        }
        // Respawn also calls closeContainer on a still-live player. Defer only UI callers.
        boolean voluntary = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames ->
                frames.limit(8).anyMatch(frame -> frame.getDeclaringClass() == AbstractContainerScreen.class
                        || frame.getDeclaringClass() == CharacterButton.class));
        if (voluntary) {
            pending.closing = true;
        }
        return voluntary;
    }

    public static boolean transition(Screen next) {
        if (pending == null || Minecraft.getInstance().screen != pending.screen || next == pending.screen) {
            return false;
        }
        if (pending.closing && pending.current() && (next == null || next instanceof CharacterScreen)) {
            pending.next = next;
            return true;
        }
        pending.detach();
        return false;
    }

    private void detach() {
        if (!detached && token != 0) {
            if (sameCursor()) {
                owner.inventoryMenu.setCarried(ItemStack.EMPTY);
            }
            control(Action.CANCEL);
        }
        detached = true;
    }

    public static void tick() {
        CreativeArmorClient active = pending;
        if (active == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() != active.owner.connection || mc.player != active.owner) {
            active.detach();
            pending = null;
        } else if (!active.current() || Util.getMillis() - active.started > 15000) {
            active.detach();
            if (active.token == 0 || Util.getMillis() - active.started > 15000) {
                active.finish();
            }
        }
    }

    private void finish() {
        pending = null;
        if (closing && current()) {
            owner.closeContainer();
            if (next != null) {
                Minecraft.getInstance().setScreen(next);
            }
        }
    }
}
