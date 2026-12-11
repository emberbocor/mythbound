package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Endermen ignore the stare of players with stare immunity; NeoForge has an event and Forge uses the target event. */
@Mixin(EnderMan.class)
public abstract class EnderManMixin {
    @Inject(method = "isBeingStaredBy", at = @At("RETURN"), cancellable = true)
    private void mythbound$stare(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !MythboundEvents.allowEndermanStare(player)) {
            cir.setReturnValue(false);
        }
    }
}
