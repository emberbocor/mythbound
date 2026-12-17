package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.CreativeArmorClient;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeInventoryListener;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeArmorMixin extends AbstractContainerScreen<CreativeModeInventoryScreen.ItemPickerMenu>
        implements CreativeArmorClient.ListenerAccess {
    @Shadow private CreativeInventoryListener listener;
    @Unique private boolean mythbound$drag;

    protected CreativeArmorMixin(CreativeModeInventoryScreen.ItemPickerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
    private void mythbound$click(Slot slot, int index, int button, ContainerInput input, CallbackInfo ci) {
        CreativeModeInventoryScreen screen = (CreativeModeInventoryScreen) (Object) this;
        boolean drag = input == ContainerInput.QUICK_CRAFT;
        int header = drag ? AbstractContainerMenu.getQuickcraftHeader(button) : -1;
        if (header == 0) {
            mythbound$drag = false;
        }
        if (drag && mythbound$drag || CreativeArmorClient.frozen(screen)
                || CreativeArmorClient.click(screen, slot, button, input, quickCraftSlots)) {
            mythbound$drag = drag && header != 2;
            ci.cancel();
        }
    }

    @Override
    public void mythbound$publish(Runnable update) {
        var inventory = minecraft.player.inventoryMenu;
        inventory.removeSlotListener(listener);
        try {
            update.run();
        } finally {
            inventory.addSlotListener(listener);
        }
    }
}
