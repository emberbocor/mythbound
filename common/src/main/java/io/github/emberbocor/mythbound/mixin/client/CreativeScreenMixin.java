package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.CreativeArmorClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class CreativeScreenMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void mythbound$transition(Screen next, CallbackInfo ci) {
        if (CreativeArmorClient.transition(next)) {
            ci.cancel();
        }
    }
}
