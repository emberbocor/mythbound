package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Forging abilities: the crafting result carries its bonus before it is shown and taken (shift-click included). */
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuMixin {
    @Redirect(method = "slotChangedCraftingGrid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/inventory/ResultContainer;setItem(ILnet/minecraft/world/item/ItemStack;)V"))
    private static void mythbound$forge(ResultContainer slots, int slot, ItemStack result, AbstractContainerMenu menu, ServerLevel level,
                                        Player player, CraftingContainer container, ResultContainer resultSlots, RecipeHolder<CraftingRecipe> recipeHint) {
        MythboundEvents.crafted(player, result);
        slots.setItem(slot, result);
    }
}
