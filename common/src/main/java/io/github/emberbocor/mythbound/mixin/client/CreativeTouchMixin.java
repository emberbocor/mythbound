package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.CreativeArmorClient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class CreativeTouchMixin {
    @Unique private static final String mythbound$click = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;"
            + "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V";
    @Shadow private Slot clickedSlot;
    @Shadow private ItemStack lastQuickMoved;
    @Shadow private boolean doubleclick;
    @Shadow private long quickdropTime;
    @Shadow protected boolean isQuickCrafting;

    @Shadow
    private Slot getHoveredSlot(double x, double y) {
        throw new AssertionError();
    }

    @Inject(method = "mouseReleased", at = @At(value = "INVOKE", target = mythbound$click, ordinal = 0), cancellable = true)
    private void mythbound$shiftAll(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof CreativeModeInventoryScreen screen && CreativeArmorClient.shiftAll(screen,
                getHoveredSlot(event.x(), event.y()), lastQuickMoved)) {
            doubleclick = false;
            isQuickCrafting = false;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At(value = "INVOKE", target = mythbound$click, ordinal = 2), cancellable = true)
    private void mythbound$release(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof CreativeModeInventoryScreen screen && CreativeArmorClient.touch(screen,
                clickedSlot, getHoveredSlot(event.x(), event.y()), event.button())) {
            screen.clearDraggingState();
            isQuickCrafting = false;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At(value = "INVOKE", target = mythbound$click, ordinal = 0), cancellable = true)
    private void mythbound$quickDrop(MouseButtonEvent event, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof CreativeModeInventoryScreen screen && CreativeArmorClient.touch(screen,
                clickedSlot, getHoveredSlot(event.x(), event.y()), 2)) {
            quickdropTime = Util.getMillis() + 750L;
            cir.setReturnValue(true);
        }
    }
}
