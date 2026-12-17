package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.NaturalWingsEquipment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Equippable.class)
public abstract class EquippableMixin {
    @Shadow
    public abstract EquipmentSlot slot();

    // Both methods read the actor's level after vanilla validation, before any mutation.
    @Inject(method = "swapWithEquipmentSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;level()Lnet/minecraft/world/level/Level;"), cancellable = true)
    private void mythbound$swap(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> cir) {
        mythbound$check(player, player, stack, cir);
    }

    @Inject(method = "equipOnTarget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;level()Lnet/minecraft/world/level/Level;"), cancellable = true)
    private void mythbound$equip(Player actor, LivingEntity target, ItemStack stack, CallbackInfoReturnable<InteractionResult> cir) {
        if (target instanceof Player recipient) {
            mythbound$check(actor, recipient, stack, cir);
        }
    }

    @Unique
    private void mythbound$check(Player actor, Player recipient, ItemStack stack, CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = MythboundEvents.beforeArmorUse(actor, recipient, slot(), stack);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }

    @Inject(method = "swapWithEquipmentSlot", at = @At("RETURN"), cancellable = true)
    private void mythbound$swapResult(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> cir) {
        mythbound$serverSwing(player, cir);
    }

    @Inject(method = "equipOnTarget", at = @At("RETURN"), cancellable = true)
    private void mythbound$equipResult(Player actor, LivingEntity target, ItemStack stack, CallbackInfoReturnable<InteractionResult> cir) {
        if (target instanceof Player) {
            mythbound$serverSwing(actor, cir);
        }
    }

    /** The client deferred its swing. Keep the original item transformation on a real success. */
    @Unique
    private void mythbound$serverSwing(Player actor, CallbackInfoReturnable<InteractionResult> cir) {
        if (actor instanceof ServerPlayer && NaturalWingsEquipment.isArmor(slot())
                && cir.getReturnValue() instanceof InteractionResult.Success success
                && success.swingSource() == InteractionResult.SwingSource.CLIENT) {
            cir.setReturnValue(new InteractionResult.Success(InteractionResult.SwingSource.SERVER, success.itemContext()));
        }
    }
}
