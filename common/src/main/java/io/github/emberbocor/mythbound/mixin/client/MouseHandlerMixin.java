package io.github.emberbocor.mythbound.mixin.client;

import net.minecraft.client.MouseHandler;
import io.github.emberbocor.mythbound.core.client.screen.EvolutionScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onMove(JDD)V", at = @At("RETURN"))
    private void mythbound$observe(long handle, double x, double y, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getWindow() != null && mc.getWindow().handle() == handle && mc.screen instanceof EvolutionScreen dialog) {
            dialog.pointerMoved(MouseHandler.getScaledXPos(mc.getWindow(), x), MouseHandler.getScaledYPos(mc.getWindow(), y));
        }
    }
}
