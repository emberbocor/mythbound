package io.github.emberbocor.mythbound.mixin.client;

import io.github.emberbocor.mythbound.core.client.ArmorUse;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Unique
    private static final String mythbound$interact = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;interact("
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;"
            + "Lnet/minecraft/world/phys/EntityHitResult;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;";
    @Unique
    private static final String mythbound$use = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;useItem("
            + "Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;";

    @Inject(method = "startUseItem()V", at = {
            @At(value = "INVOKE", target = mythbound$interact),
            @At(value = "INVOKE", target = mythbound$use)
    }, require = 2)
    private void mythbound$beginArmorUse(CallbackInfo ci) {
        ArmorUse.begin();
    }

    /** Let vanilla send the packet first, then stop fallback to self or the other hand. */
    @Inject(method = "startUseItem()V", at = {
            @At(value = "INVOKE", target = mythbound$interact, shift = At.Shift.AFTER),
            @At(value = "INVOKE", target = mythbound$use, shift = At.Shift.AFTER)
    }, require = 2, cancellable = true)
    private void mythbound$finishArmorUse(CallbackInfo ci) {
        if (ArmorUse.finish()) {
            ci.cancel();
        }
    }
}
