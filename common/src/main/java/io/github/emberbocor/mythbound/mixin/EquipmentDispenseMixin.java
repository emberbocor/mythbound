package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.ArmorTransactions;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.EquipmentDispenseItemBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(EquipmentDispenseItemBehavior.class)
public abstract class EquipmentDispenseMixin {
    /** Use the chosen target after loader checks. A false result would eject the item. */
    @Inject(method = "dispenseEquipment", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;split(I)Lnet/minecraft/world/item/ItemStack;"),
            locals = LocalCapture.CAPTURE_FAILHARD, cancellable = true)
    private static void mythbound$dispense(BlockSource source, ItemStack stack, CallbackInfoReturnable<Boolean> cir,
                                           BlockPos pos, List<LivingEntity> candidates, LivingEntity target, EquipmentSlot slot) {
        if (target instanceof ServerPlayer player && ArmorTransactions.rejectDispenser(player, slot, stack)) {
            cir.setReturnValue(true);
        }
    }
}
