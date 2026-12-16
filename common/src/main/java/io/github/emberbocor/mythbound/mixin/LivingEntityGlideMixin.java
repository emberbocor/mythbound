package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The glide skill and wings: elytra gliding without an elytra (no loader has a glide event on all three). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGlideMixin {
    @Inject(method = "canGlide", at = @At("HEAD"), cancellable = true)
    private void mythbound$canGlide(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof Player player && !player.isFallFlying() && MythboundEvents.canGlide(player)) {
            cir.setReturnValue(MythboundEvents.allowGlide.test(player));
        }
    }

    /** Natural flight never uses the equipped glider. Legacy flight still wears a real glider. */
    @Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
    private void mythbound$updateFallFlying(CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && MythboundEvents.canGlide(player)
                && (AbilityRuntime.state(player).flight.continuing(player) || !mythbound$wearsGlider(player))) {
            player.checkFallDistanceAccumulation();
            if (!MythboundEvents.allowGlide.test(player)) {
                player.stopFallFlying();
            }
            ci.cancel();
        }
    }

    @Unique
    private static boolean mythbound$wearsGlider(LivingEntity self) {
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            if (LivingEntity.canGlideUsing(self.getItemBySlot(slot), slot)) {
                return true;
            }
        }
        return false;
    }
}
