package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.ArmorTransactions;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(AbstractContainerMenu.class)
public abstract class ContainerArmorMixin {
    @Shadow
    private int quickcraftStatus;
    @Shadow
    @Final
    private Set<Slot> quickcraftSlots;

    @Unique
    private int mythbound$bundleCount;

    @Unique
    private static final String mythbound$override = "Lnet/minecraft/world/inventory/AbstractContainerMenu;tryItemClickBehaviourOverride("
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/inventory/ClickAction;"
            + "Lnet/minecraft/world/inventory/Slot;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z";

    @Inject(method = "doClick", at = @At("HEAD"), cancellable = true)
    private void mythbound$checkArmor(int index, int button, ContainerInput input, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (!ArmorTransactions.handles(menu, player)) {
            return;
        }
        if (input == ContainerInput.QUICK_CRAFT && quickcraftStatus == AbstractContainerMenu.QUICKCRAFT_HEADER_CONTINUE
                && AbstractContainerMenu.getQuickcraftHeader(button) == AbstractContainerMenu.QUICKCRAFT_HEADER_END) {
            ArmorTransactions.filterDrag(player, quickcraftSlots, menu.getCarried());
        } else if (input == ContainerInput.SWAP && quickcraftStatus == 0 && ArmorTransactions.armorIndex(index)
                && (button >= 0 && button < Inventory.SELECTION_SIZE || button == Inventory.SLOT_OFFHAND)) {
            Slot target = menu.getSlot(index);
            if (ArmorTransactions.stopSwap(player, target, player.getInventory().getItem(button))) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "doClick", at = @At(value = "INVOKE", target = mythbound$override), cancellable = true)
    private void mythbound$checkBundle(int index, int button, ContainerInput input, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        mythbound$bundleCount = 0;
        if (button == 1 && ArmorTransactions.armorIndex(index) && ArmorTransactions.handles(menu, player)) {
            ItemStack carried = menu.getCarried();
            if (ArmorTransactions.stopBundle(player, menu.getSlot(index), carried)) {
                ci.cancel();
            } else if (player instanceof ServerPlayer && carried.getItem() instanceof BundleItem) {
                // Vanilla only plays removal when the entire selected stack fits.
                BundleContents contents = carried.get(DataComponents.BUNDLE_CONTENTS);
                if (contents != null && !contents.isEmpty()) {
                    int selected = contents.getSelectedItemIndex();
                    mythbound$bundleCount = contents.items().get(selected < 0 || selected >= contents.size() ? 0 : selected).count();
                }
            }
        }
    }

    // This branch runs only when neither the loader nor either stack handled the click.
    @Inject(method = "doClick", slice = @Slice(from = @At(value = "INVOKE", target = mythbound$override)),
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z", ordinal = 0), cancellable = true)
    private void mythbound$checkPickup(int index, int button, ContainerInput input, Player player, CallbackInfo ci) {
        AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
        if (ArmorTransactions.armorIndex(index) && ArmorTransactions.handles(menu, player)
                && ArmorTransactions.rejectPickup(player, menu.getSlot(index), menu.getCarried())) {
            ci.cancel();
        }
    }

    @Inject(method = "doClick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;setChanged()V"),
            locals = LocalCapture.CAPTURE_FAILHARD)
    private void mythbound$bundleSound(int index, int button, ContainerInput input, Player player, CallbackInfo ci,
                                       Inventory inventory, ClickAction action, Slot slot, ItemStack previous, ItemStack carried) {
        if (player instanceof ServerPlayer server && button == 1 && ArmorTransactions.armorIndex(index)
                && ArmorTransactions.handles((AbstractContainerMenu) (Object) this, player)
                && previous.isEmpty() && slot.hasItem() && slot.getItem().getCount() == mythbound$bundleCount
                && carried.getItem() instanceof BundleItem
                && carried.has(DataComponents.BUNDLE_CONTENTS) && ArmorTransactions.canUseBundle.test(carried)) {
            ArmorTransactions.bundleSound(server);
        }
    }

    // Only the overflow branch of SWAP drops the previous armor.
    @Inject(method = "doClick", at = @At(value = "INVOKE", ordinal = 2, shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/entity/player/Player;drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private void mythbound$overflowSwing(int index, int button, ContainerInput input, Player player, CallbackInfo ci) {
        if (input == ContainerInput.SWAP && player instanceof ServerPlayer server && ArmorTransactions.armorIndex(index)
                && ArmorTransactions.handles((AbstractContainerMenu) (Object) this, player)) {
            server.swing(InteractionHand.MAIN_HAND, true);
        }
    }
}
