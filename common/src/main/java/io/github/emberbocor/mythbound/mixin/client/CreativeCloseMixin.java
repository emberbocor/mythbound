package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.CreativeArmorClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
public abstract class CreativeCloseMixin {
    @Inject(method = "closeContainer", at = @At("HEAD"), cancellable = true)
    private void mythbound$close(CallbackInfo ci) {
        if (CreativeArmorClient.deferClose((LocalPlayer) (Object) this)) {
            ci.cancel();
        }
    }
}
