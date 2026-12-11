package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Players with a piglin neutral passive count as wearing gold armor; NeoForge only has an item hook for this. */
@Mixin(PiglinAi.class)
public abstract class PiglinAiMixin {
    @Inject(method = "isWearingSafeArmor", at = @At("RETURN"), cancellable = true)
    private static void mythbound$piglinNeutral(LivingEntity livingEntity, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && MythboundEvents.piglinNeutral(livingEntity)) {
            cir.setReturnValue(true);
        }
    }
}
