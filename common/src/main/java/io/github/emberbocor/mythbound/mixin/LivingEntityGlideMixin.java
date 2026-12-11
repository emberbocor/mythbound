package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The glide skill: elytra gliding without an elytra (no loader has a glide event on all three). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityGlideMixin {
    @Inject(method = "canGlide", at = @At("HEAD"), cancellable = true)
    private void mythbound$canGlide(CallbackInfoReturnable<Boolean> cir) {
        if (MythboundEvents.canGlide((LivingEntity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    /** Vanilla damages a glider item here, and there is none. */
    @Inject(method = "updateFallFlying", at = @At("HEAD"), cancellable = true)
    private void mythbound$updateFallFlying(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (MythboundEvents.canGlide(self)) {
            self.checkFallDistanceAccumulation();
            ci.cancel();
        }
    }
}
