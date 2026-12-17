package io.github.emberbocor.mythbound.mixin.client;

import com.mojang.blaze3d.platform.Window;
import io.github.emberbocor.mythbound.core.client.screen.EvolutionScreen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowMixin {
    @Inject(method = "onFocus(JZ)V", at = @At("RETURN"))
    private void mythbound$observe(long handle, boolean focused, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!focused && mc != null && mc.getWindow() != null && mc.getWindow().handle() == handle && mc.screen instanceof EvolutionScreen dialog) {
            dialog.focusLost();
        }
    }
}
