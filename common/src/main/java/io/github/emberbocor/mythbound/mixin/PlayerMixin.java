package io.github.emberbocor.mythbound.mixin;

import io.github.emberbocor.mythbound.core.MythboundEvents;
import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    /** A late jump packet would otherwise stop a glide already started by Sky Launch. */
    @Inject(method = "tryToStartFallFlying()Z", at = @At("HEAD"), cancellable = true)
    private void mythbound$alreadyLaunched(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player && AbilityRuntime.state(player).flight.duplicateStart(player)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tryToStartFallFlying()Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;startFallFlying()V"))
    private void mythbound$startGlide(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ServerPlayer player) {
            AbilityRuntime.state(player).flight.started(player);
        }
    }

    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float mythbound$scaleExhaustion(float amount) {
        return MythboundEvents.exhaustion((Player) (Object) this, amount);
    }
}
