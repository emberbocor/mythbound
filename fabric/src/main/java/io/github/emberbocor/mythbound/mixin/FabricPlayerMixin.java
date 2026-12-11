package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fabric has no critical hit or step vibration events: critical abilities change the critical hit of
 * {@code Player.attack}, silent steps keep the step sound without the vibration. NeoForge and Forge use their events.
 */
@Mixin(Player.class)
public abstract class FabricPlayerMixin {
    @Unique
    @Nullable
    private Entity mythbound$attackTarget;
    @Unique
    private float mythbound$criticalMultiplier = 1.5F;

    @Inject(method = "attack", at = @At("HEAD"))
    private void mythbound$attackStart(Entity entity, CallbackInfo ci) {
        mythbound$attackTarget = entity;
        mythbound$criticalMultiplier = 1.5F;
    }

    @ModifyVariable(method = "attack", at = @At("STORE"), ordinal = 2)
    private boolean mythbound$critical(boolean critical) {
        if (mythbound$attackTarget == null) {
            return critical;
        }
        AbilityRuntime.Critical result = MythboundEvents.critical((Player) (Object) this, mythbound$attackTarget, critical, 1.5F);
        mythbound$criticalMultiplier = result.multiplier();
        return result.critical();
    }

    @ModifyConstant(method = "attack", constant = @Constant(floatValue = 1.5F))
    private float mythbound$criticalMultiplier(float multiplier) {
        return mythbound$criticalMultiplier;
    }

    @Inject(method = "getMovementEmission", at = @At("RETURN"), cancellable = true)
    private void mythbound$silentSteps(CallbackInfoReturnable<Entity.MovementEmission> cir) {
        if (cir.getReturnValue() == Entity.MovementEmission.ALL && !MythboundEvents.allowStepVibration((Player) (Object) this)) {
            cir.setReturnValue(Entity.MovementEmission.SOUNDS);
        }
    }
}
