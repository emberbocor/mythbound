package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.ArmorTransactions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(InventoryMenu.class)
public abstract class InventoryArmorMixin {
    /** Only the fourth transfer targets an empty humanoid armor slot. */
    @Inject(method = "quickMoveStack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/InventoryMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z",
            ordinal = 3), locals = LocalCapture.CAPTURE_FAILHARD, cancellable = true)
    private void mythbound$quickEquip(Player player, int index, CallbackInfoReturnable<ItemStack> cir,
                                     ItemStack clicked, Slot source, ItemStack stack, EquipmentSlot equipment, int destination) {
        InventoryMenu menu = (InventoryMenu) (Object) this;
        if (ArmorTransactions.handles(menu, player)
                && ArmorTransactions.rejectPlacement(player, menu.getSlot(destination), stack)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }
}
