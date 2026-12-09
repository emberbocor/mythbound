package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fabric has no events to change damage amounts or item use time; NeoForge and Forge use their events. */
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
}
