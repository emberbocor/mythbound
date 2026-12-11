package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.NightSight;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Night sight abilities brighten the lightmap. Optional: renderer mods that replace the lightmap turn it off. */
@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapRenderStateExtractorMixin {
    @Inject(method = "extract", at = @At("TAIL"), require = 0)
    private void mythbound$nightSight(LightmapRenderState renderState, float partialTicks, CallbackInfo ci) {
        NightSight.applied();
        if (renderState.needsUpdate) {
            renderState.nightVisionEffectIntensity = Math.max(renderState.nightVisionEffectIntensity, NightSight.strength());
        }
    }
}
