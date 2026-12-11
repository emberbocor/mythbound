package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fabric has no events to change damage amounts, item use time, mob detection range, swimming speed or which mob
 * effects apply; NeoForge and Forge use their events and attributes.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Shadow
    protected int useItemRemaining;

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float mythbound$modifyDamage(float amount, ServerLevel level, DamageSource source) {
        return MythboundEvents.modifyDamage((LivingEntity) (Object) this, source, amount);
    }

    @Inject(method = "updateUsingItem", at = @At("HEAD"))
    private void mythbound$useItemTick(ItemStack stack, CallbackInfo ci) {
        useItemRemaining = MythboundEvents.useItemTick((LivingEntity) (Object) this, stack, useItemRemaining);
    }

    @Inject(method = "getVisibilityPercent", at = @At("RETURN"), cancellable = true)
    private void mythbound$visibility(@Nullable Entity targetingEntity, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(MythboundEvents.visibility((LivingEntity) (Object) this, targetingEntity, cir.getReturnValue()));
    }

    @ModifyArg(method = "travelInWater", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"), index = 0)
    private float mythbound$swimSpeed(float speed) {
        return (float) (speed * MythboundEvents.swimSpeed((LivingEntity) (Object) this));
    }

    @Inject(method = "canBeAffected", at = @At("RETURN"), cancellable = true)
    private void mythbound$canBeAffected(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !MythboundEvents.canBeAffected((LivingEntity) (Object) this, effect)) {
            cir.setReturnValue(false);
        }
    }
}
