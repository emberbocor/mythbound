package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.LavaSwimAbility;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inverted healing potions and lava swimming for players; no loader has events for either. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityStatusMixin {
    @Inject(method = "isInvertedHealAndHarm", at = @At("HEAD"), cancellable = true)
    private void mythbound$invertedHealing(CallbackInfoReturnable<Boolean> cir) {
        if (MythboundEvents.invertedHealing((LivingEntity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @ModifyArg(method = "travelInLava", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"), index = 0)
    private float mythbound$lavaAcceleration(float speed) {
        LavaSwimAbility swim = MythboundEvents.lavaSwim((LivingEntity) (Object) this);
        return swim == null ? speed : speed * swim.acceleration();
    }

    @ModifyArg(method = "travelInLava", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;"), index = 0)
    private double mythbound$lavaDrag(double drag) {
        LavaSwimAbility swim = MythboundEvents.lavaSwim((LivingEntity) (Object) this);
        return swim == null ? drag : swim.drag();
    }
}
